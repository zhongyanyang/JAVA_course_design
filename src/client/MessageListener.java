package client;

import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;

import client.controller.ChatController;
import client.controller.LoginController;
import client.controller.VoiceCallController;
import client.handler.ClientMessageHandler;
import client.handler.ClientMessageHandlerFactory;
import client.model.ClientModel;
import info.Chat_info;
import info.File_info;
import info.encap_info;
import io.IOStream;

/*
    消息监听器，负责接收和处理后端，即服务器发送的消息
*/

public class MessageListener extends Thread {
    private Socket socket;   // 与服务器连接的Socket
    private ClientModel model; // 客户端数据模型
    private LoginController loginController; // 登录控制器
    private ChatController chatController; // 聊天控制器
    private VoiceCallController voiceCallController; // 语音通话控制器
    private volatile boolean running; // 运行标志位
    private ClientMessageHandlerFactory handlerFactory; // 消息处理器工厂
    private MessageSender messageSender; // 消息发送器，用于重连
    
    // 静态引用，用于处理自己发送的文件消息
    private static MessageListener instance;

    /*
        构造函数
    */
    public MessageListener(Socket socket, ClientModel model, 
                          LoginController loginController, 
                          ChatController chatController,
                           VoiceCallController voiceCallController) {
        this.socket = socket;   // 与服务器连接的Socket
        this.model = model;     // 客户端数据模型
        this.loginController = loginController; // 登录控制器
        this.chatController = chatController; // 聊天控制器
        this.voiceCallController = voiceCallController; // 语音通话控制器
        this.running = true;   // 运行标志位
        this.handlerFactory = new ClientMessageHandlerFactory(model, loginController, chatController, voiceCallController);
        instance = this; // 保存实例引用
    }
    
    /**
     * 更新聊天控制器引用
     * @param chatController 新的聊天控制器
     */
    public void setChatController(ChatController chatController) {
        this.chatController = chatController;
        // 获取或创建语音通话控制器
        this.voiceCallController = chatController.getVoiceCallController();
        // 同时更新消息处理器工厂中的引用
        this.handlerFactory = new ClientMessageHandlerFactory(model, loginController, chatController, voiceCallController);
    }
    
    /**
     * 设置消息发送器，用于重连
     */
    public void setMessageSender(MessageSender messageSender) {
        this.messageSender = messageSender;
    }

    @Override
    public void run() {
        final long timeout = Long.getLong("chat.timeout.ms",15000L);
        final java.util.concurrent.atomic.AtomicLong lastSeen = new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
        java.util.concurrent.ScheduledExecutorService heartbeat = java.util.concurrent.Executors.newScheduledThreadPool(2,r -> {
            Thread thread = new Thread(r,"client-heartbeat"); thread.setDaemon(true); return thread;
        });
        // A separate watchdog can close the socket even when a write is stalled.
        heartbeat.scheduleAtFixedRate(() -> {
            if (running && java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-lastSeen.get()) > timeout)
                IOStream.close(socket);
        },1,1,java.util.concurrent.TimeUnit.SECONDS);
        heartbeat.scheduleAtFixedRate(() -> {
            if (!running || socket.isClosed()) return;
            encap_info ping = new encap_info(); ping.set_type(9); IOStream.writeMessage(socket,ping);
        },0,3,java.util.concurrent.TimeUnit.SECONDS);
        try {
            socket.setTcpNoDelay(true);
            while (running && !socket.isClosed()) {
                Object obj=IOStream.readMessage(socket);
                if (!(obj instanceof encap_info)) break;
                lastSeen.set(System.nanoTime());
                encap_info info=(encap_info)obj;
                if (info.get_type()==9) continue;
                if (info.get_type()==10) {
                    FileTransferClient.forSocket(socket).handle(info.get_transfer_info());
                    continue;
                }
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (messageSender != null && messageSender.getSocket() != socket) return;
                    ClientMessageHandler handler=handlerFactory.getHandler(info.get_type());
                    if (handler!=null) handler.handle(info);
                });
            }
        } catch (Exception e) { System.err.println("连接结束："+e.getMessage()); }
        finally {
            heartbeat.shutdownNow(); IOStream.close(socket); FileTransferClient.release(socket);
            boolean unexpected=running && messageSender!=null && messageSender.getSocket()==socket; running=false;
            if (unexpected) javax.swing.SwingUtilities.invokeLater(() -> {
                if (messageSender.getSocket()!=socket) return;
                model.setOnlineUsers(new java.util.ArrayList<>());
                model.setLoggedIn(false);
                if (loginController!=null) loginController.onConnectionLost();
            });
        }
    }

    /*
        停止监听线程
    */
    public void stopListening() {
        this.running = false;
        IOStream.close(socket);
        FileTransferClient.release(socket);
        // 中断线程，如果它在阻塞状态
        this.interrupt();
    }
    
    /**
     * 更新Socket
     */
    public void updateSocket(Socket socket) {
        this.socket = socket;
    }
    
    /**
     * 处理自己发送的文件消息
     * @param fileInfo 文件信息
     * @param chatInfo 聊天信息
     */
    public static void notifyFileMessage(File_info fileInfo, Chat_info chatInfo) {
        if (instance == null || instance.chatController == null) return;
        encap_info message = new encap_info(); message.set_type(7); message.set_file_info(fileInfo);
        ClientMessageHandler handler=instance.handlerFactory.getHandler(7);
        if (handler!=null) handler.handle(message);
    }
}
