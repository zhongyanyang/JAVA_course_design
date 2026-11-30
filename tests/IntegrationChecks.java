import Server.*;
import client.*;
import info.*;
import io.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Real loopback sockets, real production relay/client, isolated working directory. */
public class IntegrationChecks {
    static int checks;
    static void check(boolean ok,String name) {
        if(!ok) throw new AssertionError(name);
        checks++; System.out.println("PASS " + name);
    }
    static void waitFor(BooleanSupplier condition,long timeout,String name) throws Exception {
        long end=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(timeout);
        while(System.nanoTime()<end) {if(condition.getAsBoolean()){check(true,name);return;}Thread.sleep(10);}
        throw new AssertionError("TIMEOUT " + name);
    }
    static class Peer implements AutoCloseable {
        final Socket socket;
        final String user;
        final BlockingQueue<encap_info> messages=new LinkedBlockingQueue<>();
        final List<Transfer_info> transfers=new CopyOnWriteArrayList<>();
        final ScheduledExecutorService heartbeat;
        final FileTransferClient files;
        volatile boolean automatic=true;
        volatile boolean heartbeats=true;
        Peer(int port,String user) throws Exception {
            this.user=user;socket=new Socket("127.0.0.1",port);socket.setTcpNoDelay(true);
            files=FileTransferClient.forSocket(socket);
            heartbeat=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r);t.setDaemon(true);return t;});
            heartbeat.scheduleAtFixedRate(()->{if(heartbeats){encap_info ping=new encap_info();ping.set_type(9);IOStream.writeMessage(socket,ping);}},0,400,TimeUnit.MILLISECONDS);
            Thread reader=new Thread(()->{
                try {
                    while(!socket.isClosed()) {
                        Object obj=IOStream.readMessage(socket);if(!(obj instanceof encap_info))break;
                        encap_info m=(encap_info)obj;
                        if(m.get_type()==10) {
                            Transfer_info transfer=m.get_transfer_info();transfers.add(transfer);
                            if(automatic)files.handle(transfer);
                        } else if(m.get_type()!=9) messages.offer(m);
                    }
                } finally {FileTransferClient.release(socket);}
            },"test-reader-"+user);reader.setDaemon(true);reader.start();
            Login_info login=new Login_info();login.setUserName(user);login.setPassword("test-pass");
            encap_info request=new encap_info();request.set_type(3);request.set_login_info(login);send(request);
            encap_info response=await(m->m.get_type()==3 && user.equals(m.get_login_info().getUserName()),4000);
            check(response.get_login_info().getLoginSuccessFlag(),"login "+user);
        }
        void send(encap_info m) {if(!IOStream.writeMessage(socket,m))throw new AssertionError("socket write failed");}
        encap_info await(Predicate<encap_info> predicate,long timeout) throws Exception {
            long end=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(timeout);
            while(System.nanoTime()<end){encap_info m=messages.poll(100,TimeUnit.MILLISECONDS);if(m!=null&&predicate.test(m))return m;}
            throw new AssertionError("Expected message not received by "+user);
        }
        public void close(){heartbeat.shutdownNow();IOStream.close(socket);FileTransferClient.release(socket);}
    }
    static encap_info chat(String from,String to,String text,Integer group) {
        Chat_info info=new Chat_info();info.setFrom_username(from);info.setTo_username(to);info.setText(text);
        info.setType(group!=null);if(group!=null)info.setGroup_id(group);
        encap_info m=new encap_info();m.set_type(4);m.set_chat_info(info);return m;
    }
    static byte[] hash(Path path) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];
        try(InputStream in=Files.newInputStream(path)){int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}return digest.digest();
    }
    static Path sample(String name,int size) throws Exception {
        Path path=Path.of(name);Random random=new Random(45);byte[] block=new byte[65536];
        try(OutputStream out=Files.newOutputStream(path)){while(size>0){random.nextBytes(block);int n=Math.min(size,block.length);out.write(block,0,n);size-=n;}}
        return path;
    }
    static String transfer(Peer sender,Peer recipient,Path path,Integer group) throws Exception {
        int before=sender.transfers.size();
        check(sender.files.send(sender.user,recipient.user,group!=null,group==null?0:group,path.toFile(),"integration"),"schedule background transfer "+path);
        waitFor(()->sender.transfers.stream().skip(before).anyMatch(t->"ACK".equals(t.stage)&&"END".equals(t.description)),30000,"receiver-confirmed transfer "+path);
        Transfer_info last=sender.transfers.stream().skip(before).filter(t->"ACK".equals(t.stage)&&"END".equals(t.description)).reduce((a,b)->b).orElseThrow();
        waitFor(()->recipient.files.receivedPath(last.id)!=null,3000,"disk-backed completion");
        check(!path.toAbsolutePath().equals(recipient.files.receivedPath(last.id)) && Arrays.equals(hash(path),hash(recipient.files.receivedPath(last.id))),"file SHA-256 "+path);
        return last.id;
    }
    static Transfer_info begin(Peer sender, Peer recipient, long size) throws Exception {
        Transfer_info meta=new Transfer_info();meta.stage="BEGIN";meta.id=UUID.randomUUID().toString();
        meta.from=sender.user;meta.to=recipient.user;meta.fileName="controlled.bin";meta.size=size;
        sender.send(Transfer_info.message(meta));
        waitFor(()->sender.transfers.stream().anyMatch(t->meta.id.equals(t.id)&&"ACK".equals(t.stage)&&"BEGIN".equals(t.description)),3000,"controlled transfer begins");
        return meta;
    }
    static void expectFailure(Peer peer,String id,String name) throws Exception {
        waitFor(()->peer.transfers.stream().anyMatch(t->id.equals(t.id)&&"ERROR".equals(t.stage)),3000,name);
        check(peer.files.receivedPath(id)==null,"failed transfer never published: "+name);
    }
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless","true");System.setProperty("chat.test.silent","true");System.setProperty("chat.timeout.ms","3000");
        for(String user:List.of("alice","bob","carol","outsider")) new FileIO().writeUser(user,"test-pass");
        ServerEvents quiet=new ServerEvents(){public void appendLog(String s){}public void updateUserList(List<String> u){}};
        try(ChatServer server=new ChatServer(0,quiet)) {
            Thread accept=new Thread(()->{try{server.serve();}catch(Exception e){throw new RuntimeException(e);}},"accept");accept.setDaemon(true);accept.start();
            try(Peer a=new Peer(server.port,"alice");Peer b=new Peer(server.port,"bob");Peer c=new Peer(server.port,"carol");Peer d=new Peer(server.port,"outsider")) {
                waitFor(()->server.online_users.size()==4,3000,"four online users");
                a.send(chat("forged-name","bob","private",null));
                encap_info privateMsg=b.await(m->m.get_type()==4&&"private".equals(m.get_chat_info().getText()),2000);
                check("alice".equals(privateMsg.get_chat_info().getFrom_username()),"server binds sender to authenticated connection");
                Group_info group=new Group_info();group.setEstablish(true);group.set_Group_name("selected-members");group.setMembers(new ArrayList<>(List.of("alice","bob","carol")));
                encap_info create=new encap_info();create.set_type(1);create.set_group_info(group);a.send(create);
                int gid=a.await(m->m.get_type()==1,2000).get_group_info().get_Group_id();
                b.await(m->m.get_type()==1,2000);c.await(m->m.get_type()==1,2000);
                a.send(chat("alice",null,"group-only",gid));
                b.await(m->m.get_type()==4&&"group-only".equals(m.get_chat_info().getText()),2000);
                c.await(m->m.get_type()==4&&"group-only".equals(m.get_chat_info().getText()),2000);
                Thread.sleep(150);
                check(d.messages.stream().noneMatch(m->m.get_type()==1||m.get_type()==4),"group excludes unselected online user");
                d.send(chat("outsider",null,"intrusion",gid));Thread.sleep(100);
                check(b.messages.stream().noneMatch(m->m.get_type()==4&&"intrusion".equals(m.get_chat_info().getText())),"nonmember cannot send into group");
                Path large=sample("large-file.bin",24*1024*1024+23);
                int before=a.transfers.size();a.files.send("alice","bob",false,0,large.toFile(),"large");
                a.send(chat("alice","carol","chat-during-transfer",null));
                c.await(m->m.get_type()==4&&"chat-during-transfer".equals(m.get_chat_info().getText()),2000);
                check(true,"chat remains responsive during file transfer");
                waitFor(()->a.transfers.stream().skip(before).anyMatch(t->"END".equals(t.description)&&"ACK".equals(t.stage)),30000,"24 MiB file above previous 10 MiB limit");
                Transfer_info end=a.transfers.stream().skip(before).filter(t->"END".equals(t.description)&&"ACK".equals(t.stage)).findFirst().orElseThrow();
                check(Arrays.equals(hash(large),hash(b.files.receivedPath(end.id))),"24 MiB SHA-256 integrity");
                List<Transfer_info> progress=a.transfers.stream().skip(before).filter(t->"DATA".equals(t.description)&&"ACK".equals(t.stage)).toList();
                check(progress.size()>300&&progress.get(0).offset==65536&&progress.get(progress.size()-1).offset==Files.size(large),"real acknowledged byte progress across hundreds of chunks");
                Path zero=sample("empty.bin",0);transfer(a,b,zero,null);
                Path unicode=sample("中文 文件名.bin",191237);String groupFile=transfer(a,b,unicode,gid);
                waitFor(()->c.transfers.stream().anyMatch(t->groupFile.equals(t.id)&&"END".equals(t.stage)),3000,"second group recipient gets file");
                check(d.transfers.stream().noneMatch(t->groupFile.equals(t.id)),"group file excludes outsider");
                java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(640,480,java.awt.image.BufferedImage.TYPE_INT_RGB);
                Path png=Path.of("test-image.png");javax.imageio.ImageIO.write(image,"png",png.toFile());transfer(a,b,png,null);
                check(Arrays.equals(hash(unicode),hash(c.files.receivedPath(groupFile))),"second group receiver disk SHA-256");
                Transfer_info cancel=begin(a,b,100000);
                a.send(Transfer_info.message(cancel.reply("CANCEL")));
                expectFailure(b,cancel.id,"sender cancel reaches receiver");
                Transfer_info reject=begin(a,b,100000);
                b.send(Transfer_info.message(reject.reply("CANCEL")));
                expectFailure(a,reject.id,"receiver cancel reaches sender");
                Transfer_info offset=begin(a,b,3);
                Transfer_info bad=offset.reply("DATA");bad.offset=1;bad.data=new byte[]{1,2,3};
                a.send(Transfer_info.message(bad));
                expectFailure(a,offset.id,"invalid chunk offset rejected");
                expectFailure(b,offset.id,"invalid chunk aborts receiver");
                Transfer_info corrupt=begin(a,b,0);
                Transfer_info wrong=corrupt.reply("END");wrong.sha256="incorrect";
                a.send(Transfer_info.message(wrong));
                expectFailure(a,corrupt.id,"invalid SHA-256 rejected");
                expectFailure(b,corrupt.id,"bad hash is never a completed file");
                // Directly exercise the production receiver as well as the relay's hash check.
                Transfer_info local=new Transfer_info();local.stage="BEGIN";local.id=UUID.randomUUID().toString();
                local.fileName="corrupt.bin";local.size=0;b.files.handle(local);
                Transfer_info localEnd=local.reply("END");localEnd.sha256="bad";b.files.handle(localEnd);
                check(b.files.receivedPath(local.id)==null,"receiver independently rejects corrupt hash");
                Transfer_info offline=new Transfer_info();offline.stage="BEGIN";offline.id=UUID.randomUUID().toString();
                offline.from="alice";offline.to="not-online";offline.fileName="x.bin";
                a.send(Transfer_info.message(offline));expectFailure(a,offline.id,"offline recipient reported");
                int concurrentStart=a.transfers.size();
                Path one=sample("concurrent-one.bin",333333),two=sample("concurrent-two.bin",777777);
                check(a.files.send("alice","bob",false,0,one.toFile(),"one")&&a.files.send("alice","carol",false,0,two.toFile(),"two"),"schedule two simultaneous file transfers");
                waitFor(()->a.transfers.stream().skip(concurrentStart).filter(t->"ACK".equals(t.stage)&&"END".equals(t.description)).count()==2,10000,"two simultaneous file transfers complete");
                for(Transfer_info done:a.transfers.stream().skip(concurrentStart).filter(t->"ACK".equals(t.stage)&&"END".equals(t.description)).toList()) {
                    boolean receivedByBob=b.files.receivedPath(done.id)!=null;
                    Peer receiver=receivedByBob?b:c;
                    Path original=receivedByBob?one:two;
                    check(Arrays.equals(hash(original),hash(receiver.files.receivedPath(done.id))),"concurrent transfer integrity "+receiver.user);
                }
                Transfer_info interrupted=begin(a,c,100000);
                c.socket.setSoLinger(true,0);c.close();
                expectFailure(a,interrupted.id,"receiver disconnect aborts in-flight transfer");
                waitFor(()->!server.online_users.contains("carol"),2000,"abrupt socket reset removes online user");
                // Live socket with no application heartbeats models a silent network failure.
                d.heartbeats=false;
                waitFor(()->!server.online_users.contains("outsider"),6000,"silent peer removed by heartbeat timeout");
                b.await(m->m.get_type()==3&&m.get_login_info().getOnlineUsers()!=null&&!m.get_login_info().getOnlineUsers().contains("outsider"),3000);
                check(true,"online list broadcast after timeout");
                try(Peer replacement=new Peer(server.port,"bob")) {
                    Thread.sleep(150);
                    check(server.userSocketMap.get("bob").getPort()==replacement.socket.getLocalPort(),"old connection cleanup preserves replacement login");
                }
                waitFor(()->!server.online_users.contains("bob"),2000,"replacement closes cleanly");
            }
        }
        System.out.println("ALL "+checks+" CHECKS PASSED");
    }
}
