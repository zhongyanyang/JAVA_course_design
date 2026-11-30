import Server.*;
import client.*;
import client.controller.*;
import client.model.*;
import client.view.*;
import info.*;
import io.*;
import javax.swing.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Production Swing/controller lifecycle smoke checks; no layout/style assertions. */
public final class LifecycleChecks {
    static int checks;
    static Object field(Object target,String name) throws Exception {
        Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);
    }
    interface Condition { boolean get() throws Exception; }
    static boolean onEdt(Condition c) throws Exception {
        FutureTask<Boolean> task=new FutureTask<>(c::get);SwingUtilities.invokeAndWait(task);return task.get();
    }
    static void waitFor(Condition c,String name) throws Exception {
        long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
        while(System.nanoTime()<limit) { if(onEdt(c)){checks++;System.out.println("PASS "+name);return;} Thread.sleep(20); }
        throw new AssertionError(name);
    }
    static ChatView findChat(java.awt.Component component, String target) {
        if (component instanceof ChatView chat && chat.getTargetId().equals(target)) return chat;
        if (component instanceof java.awt.Container container) {
            for (java.awt.Component child : container.getComponents()) {
                ChatView chat = findChat(child, target);
                if (chat != null) return chat;
            }
        }
        return null;
    }
    static void transferAck(IntegrationChecks.Peer peer,Transfer_info part) throws Exception {
        peer.send(Transfer_info.message(part));
        long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(System.nanoTime()<limit) {
            if(peer.transfers.stream().anyMatch(t->part.id.equals(t.id)&&"ACK".equals(t.stage)&&part.stage.equals(t.description)))return;
            Thread.sleep(10);
        }
        throw new AssertionError("missing "+part.stage+" acknowledgment");
    }
    public static void main(String[] args) {
        int status=0;ChatServer server=null;
        try {
            System.setProperty("chat.test.silent","true");
            for(String u:List.of("alice","bob","carol"))new FileIO().writeUser(u,"test-pass");
            server=new ChatServer(0,new ServerEvents(){public void appendLog(String s){}public void updateUserList(List<String> u){}});
            ChatServer current=server;Thread accept=new Thread(()->{try{current.serve();}catch(Exception e){throw new RuntimeException(e);}});accept.setDaemon(true);accept.start();
            Client[] ref=new Client[1];SwingUtilities.invokeAndWait(()->{ref[0]=new Client();ref[0].start();});
            Client app=ref[0];LoginController login=app.getLoginController();ClientModel model=(ClientModel)field(app,"model");
            LoginView view=(LoginView)field(login,"loginView");
            SwingUtilities.invokeAndWait(()->login.register("127.0.0.1",current.port,"new-user","test-pass","test-pass"));
            waitFor(()->new FileIO().validateUser("new-user","test-pass")&&((JButton)field(view,"registerButton")).isEnabled(),"register through production controller");
            SwingUtilities.invokeAndWait(()->login.login("127.0.0.1",current.port,"alice","test-pass"));
            waitFor(()->model.isLoggedIn()&&"alice".equals(model.getCurrentUser()),"Swing client logs in");
            waitFor(()->field(app,"contactListView")!=null&&!view.isVisible(),"contacts opens and login hides");
            try(IntegrationChecks.Peer peer=new IntegrationChecks.Peer(current.port,"bob")) {
                waitFor(()->model.getOnlineUsers().contains("bob"),"production listener updates online list");
                ContactListView workspace = (ContactListView) field(app, "contactListView");
                SwingUtilities.invokeAndWait(() -> workspace.openPrivateChat("bob"));
                waitFor(() -> {
                    ChatView chat = findChat(workspace, "bob");
                    return chat != null && chat.isShowing() && SwingUtilities.getWindowAncestor(chat) == workspace;
                }, "private chat opens inside the contacts workspace");
                ChatView[] embedded = new ChatView[1];
                SwingUtilities.invokeAndWait(() -> embedded[0] = findChat(workspace, "bob"));
                peer.send(IntegrationChecks.chat("bob","alice","production listener text",null));
                waitFor(()->model.getMessageHistory().stream().anyMatch(m->"production listener text".equals(m.getText())),"production handler delivers text to model");
                Transfer_info meta=new Transfer_info();meta.stage="BEGIN";meta.id=UUID.randomUUID().toString();meta.from="bob";meta.to="alice";meta.fileName="gui-image.png";
                java.awt.image.BufferedImage picture=new java.awt.image.BufferedImage(320,200,java.awt.image.BufferedImage.TYPE_INT_RGB);
                Path image=Path.of("gui-image.png");javax.imageio.ImageIO.write(picture,"png",image.toFile());byte[] data=Files.readAllBytes(image);meta.size=data.length;
                transferAck(peer,meta);Transfer_info part=meta.reply("DATA");part.data=data;transferAck(peer,part);
                Transfer_info end=meta.reply("END");end.offset=data.length;end.sha256=ServerTransferRelay.hex(IntegrationChecks.hash(image));transferAck(peer,end);
                waitFor(()->model.getMessageHistory().stream().anyMatch(m->m.getText().contains(meta.id)),"image completion reaches production chat model");
                waitFor(()->client.handler.FileMessageHandler.getImage(meta.id)!=null,"background image thumbnail decoded");
                SwingUtilities.invokeAndWait(()->app.getChatController().logout());
                waitFor(()->!model.isLoggedIn()&&model.getCurrentUser()==null&&field(app,"contactListView")==null&&view.isVisible(),"logout clears session and returns to login");
                waitFor(() -> !workspace.isDisplayable() && !embedded[0].isDisplayable()
                        && SwingUtilities.getWindowAncestor(embedded[0]) == null, "logout disposes embedded chats");
                SwingUtilities.invokeAndWait(()->login.login("127.0.0.1",current.port,"carol","test-pass"));
                waitFor(()->model.isLoggedIn()&&"carol".equals(model.getCurrentUser()),"same client can log into different account");
                waitFor(()->model.getMessageHistory().isEmpty(),"previous account messages cleared");
                current.close();
                waitFor(()->!model.isLoggedIn()&&view.isVisible()&&field(app,"contactListView")==null,"server shutdown returns client to login");
                waitFor(()->((JButton)field(view,"loginButton")).isEnabled(),"login retry remains enabled");
            }
            System.out.println("ALL "+checks+" LIFECYCLE CHECKS PASSED");
        } catch(Throwable t) {t.printStackTrace();status=1;}
        finally {
            if(server!=null)try{server.close();}catch(Exception ignored){}
            try{SwingUtilities.invokeAndWait(()->{for(java.awt.Window w:java.awt.Window.getWindows())w.dispose();});}catch(Exception ignored){}
        }
        System.exit(status);
    }
}
