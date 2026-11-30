package Server.handler;

import java.io.IOException;
import java.net.Socket;
import Server.ChatServer;
import Server.controller.ServerController;
import Server.ServerEvents;
import info.encap_info;

/**
 * 注册消息处理器
 */
public class RegisterMessageHandler implements MessageHandler {
    private ServerController controller;
    private ChatServer server;
    private ServerEvents serverWindow;
    
    /**
     * 构造函数
     * @param controller 服务器控制器
     * @param server 聊天服务器
     * @param serverWindow 服务器窗口
     */
    public RegisterMessageHandler(ServerController controller, ChatServer server, ServerEvents serverWindow) {
        this.controller = controller;
        this.server = server;
        this.serverWindow = serverWindow;
    }
    
    @Override
    public boolean handle(encap_info message, Socket socket, encap_info response) throws IOException {
        // 调用控制器处理注册消息
        controller.REG_handler(message, response);
        // 注册消息处理后继续处理后续消息
        return true;
    }
} 