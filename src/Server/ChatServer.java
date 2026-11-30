package Server;

import Server.view.ServerWindow;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Original Swing server plus a console mode used by integration checks. */
public class ChatServer implements AutoCloseable {
    public final List<String> online_users = new CopyOnWriteArrayList<>();
    public final List<Socket> online_sockets = new CopyOnWriteArrayList<>();
    public final Map<String,Socket> userSocketMap = new ConcurrentHashMap<>();
    public final Map<Socket,ServerHandler> SocketHandlerMap = new ConcurrentHashMap<>();
    public final ServerTransferRelay transfers = new ServerTransferRelay(this);
    public final int port;
    public final String ip;
    private final ServerSocket listener;
    private final ServerEvents events;
    private volatile boolean running=true;
    public ChatServer(int port,ServerEvents events) throws IOException {
        listener=new ServerSocket(port);this.port=listener.getLocalPort();this.events=events;
        ip=InetAddress.getLocalHost().getHostAddress();
    }
    public void serve() throws IOException {
        events.appendLog("LISTENING " + port);
        while(running) {
            try {
                Socket socket=listener.accept();
                ServerHandler handler=new ServerHandler(socket,this,events);
                SocketHandlerMap.put(socket,handler);handler.start();
            } catch(SocketException e) {if(running) throw e;}
        }
    }
    @Override public void close() throws IOException {
        running=false;listener.close();
        for(Socket socket:SocketHandlerMap.keySet()) io.IOStream.close(socket);
    }
    public void add_online_user(String user) { if(!online_users.contains(user))online_users.add(user); }
    public void remove_online_user(String user) {online_users.remove(user);}
    public void add_online_socket(Socket socket) {online_sockets.add(socket);}
    public void remove_online_socket(Socket socket) {online_sockets.remove(socket);}
    public Socket getSocketByUsername(String username) {return userSocketMap.get(username);}
    public static void main(String[] args) throws Exception {
        int port=Integer.getInteger("chat.port",6688);
        boolean console=Arrays.asList(args).contains("--headless");
        ServerEvents events;
        if(console) events=ServerEvents.console();
        else {
            final ServerWindow[] view=new ServerWindow[1];
            javax.swing.SwingUtilities.invokeAndWait(() -> {ui.AppTheme.install();view[0]=new ServerWindow();view[0].setVisible(true);});
            view[0].setServerInfo("JAVA聊天",InetAddress.getLocalHost().getHostAddress(),port);events=view[0];
        }
        try(ChatServer server=new ChatServer(port,events)) {server.serve();}
    }
}
