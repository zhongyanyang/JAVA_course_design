package Server;
import Server.controller.ServerController;
import Server.handler.MessageHandler;
import Server.handler.MessageHandlerFactory;
import Server.ServerEvents;
import info.*;
import io.IOStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.*;

/** One reader per connection and an independent watchdog for silent peers. */
public class ServerHandler extends Thread {
    private final Socket socket;
    private final ChatServer server;
    private final ServerEvents view;
    private final ServerController controller;
    private final MessageHandlerFactory handlers;
    private volatile boolean running = true;
    private volatile long lastSeen = System.nanoTime();
    private String currentUser;
    private static final long TIMEOUT_MS = Long.getLong("chat.timeout.ms", 15000L);
    public ServerHandler(Socket socket, ChatServer server, ServerEvents view) {
        this.socket = socket; this.server = server; this.view = view;
        controller = new ServerController(socket, server, view, this);
        handlers = new MessageHandlerFactory(controller, server, view, null);
    }
    @Override public void run() {
        ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "server-heartbeat-watchdog"); t.setDaemon(true); return t;
        });
        watchdog.scheduleAtFixedRate(() -> {
            if (TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - lastSeen) > TIMEOUT_MS)
                IOStream.close(socket);
        }, 1, 1, TimeUnit.SECONDS);
        try {
            socket.setTcpNoDelay(true);
            while (running && !socket.isClosed()) {
                Object obj = IOStream.readMessage(socket);
                if (!(obj instanceof encap_info)) break;
                lastSeen = System.nanoTime();
                encap_info message = (encap_info) obj;
                if (message.get_type() == 9) { IOStream.writeMessage(socket, message); continue; }
                if (message.get_type() == Transfer_info.TYPE) {
                    if (currentUser != null) server.transfers.handle(currentUser, socket, message.get_transfer_info());
                    continue;
                }
                if (currentUser == null && message.get_type() != 3 && message.get_type() != 5) continue;
                if (message.get_type() == 3 && currentUser != null) break;
                MessageHandler handler = handlers.getHandler(message.get_type());
                if (handler == null) continue;
                boolean keepReading;
                if (message.get_type() == 3 || message.get_type() == 5 || message.get_type() == 1) {
                    synchronized (server) { keepReading = handler.handle(message, socket, new encap_info()); }
                } else { keepReading = handler.handle(message, socket, new encap_info()); }
                if (message.get_type() == 3 && message.get_login_info().getLoginSuccessFlag()) {
                    currentUser = message.get_login_info().getUserName();
                    handlers.updateCurrentUser(currentUser);
                }
                if (!keepReading && message.get_type() == 2) break;
            }
        } catch (Exception e) { view.appendLog("连接结束: " + e.getMessage()); }
        finally {
            watchdog.shutdownNow();
            IOStream.close(socket);
            server.transfers.disconnect(socket);
            synchronized (server) {
                if (currentUser != null) {
                    try { controller.LogoutHandler(new encap_info(), new encap_info()); }
                    catch (IOException e) { view.appendLog(e.getMessage()); }
                }
                server.online_sockets.remove(socket); server.SocketHandlerMap.remove(socket);
            }
        }
    }
    public void shutdown() throws IOException { running = false; socket.close(); }
}
