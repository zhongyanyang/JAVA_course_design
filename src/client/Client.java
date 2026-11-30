package client;

import java.io.IOException;
import java.net.Socket;
import java.net.UnknownHostException;
import client.controller.VoiceCallController;
import client.controller.ChatController;
import client.controller.LoginController;
import client.controller.LoginController.LoginCallback;
import client.model.ClientModel;
import client.view.ContactListView;

/*
    客户端主类，负责初始化客户端并管理控制器
*/
public class Client implements LoginCallback {
    private Socket socket;   // 与服务器连接的Socket
    private ClientModel model; // 客户端数据模型
    private LoginController loginController; // 登录控制器
    private ChatController chatController; // 聊天控制器
    private VoiceCallController voiceCallController; // 语音通话控制器
    private ContactListView contactListView; // 联系人列表视图
    private MessageListener messageListener;
    private MessageSender messageSender; // 新增
    
    /*
        初始化客户端
    */
    public Client() {
        this.model = new ClientModel();
        
        // 创建一个空的 MessageSender（不包含实际的 Socket 连接）
        this.messageSender = new MessageSender(null);
        
        // 初始化控制器
        this.loginController = new LoginController(model, messageSender);
        this.loginController.setLoginCallback(this);
        
        this.chatController = new ChatController(model, messageSender);
        this.chatController.setLogoutAction(this::onLogout);
        this.voiceCallController = null; // Optional upstream voice module is disabled in lab mode.
    }
    
    /*
        连接服务器
    */
    public boolean connectToServer(String host, int port) {
        try {
            // 关闭之前的连接（如果有）
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
            
            // 停止之前的消息监听线程（如果有）
            if (messageListener != null) {
                messageListener.stopListening();
            }
            
            // 创建Socket连接
            this.socket = new Socket(host, port);
            System.out.println("连接到服务器: " + host + ":" + port);
            
            // 更新消息发送器的Socket连接
            this.messageSender.setSocket(socket);
            
            // 启动消息监听线程
            this.messageListener = new MessageListener(socket, model, loginController, chatController, voiceCallController);
            this.messageListener.setMessageSender(messageSender);
            this.messageListener.start();
            
            return true;
        } catch (UnknownHostException e) {
            System.err.println("无法解析服务器地址: " + e.getMessage());
            return false;
        } catch (IOException e) {
            System.err.println("连接服务器失败: " + e.getMessage());
            return false;
        }
    }
    
    /*
        获取登录控制器
    */
    public LoginController getLoginController() {
        return loginController;
    }
    
    /*
        获取聊天控制器
    */
    public ChatController getChatController() {
        return chatController;
    }
    
    /*
        关闭客户端连接
    */
    public void disconnect() {
        loginController.closeConnection();
        if (messageListener != null) messageListener.stopListening();
        io.IOStream.close(socket);
    }

    /*
        客户端启动入口
    */
    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> {
            ui.AppTheme.install();
            Client client = new Client();
            Runtime.getRuntime().addShutdownHook(new Thread(client::disconnect));
            client.start();
        });
    }
    
    /*
        实现LoginCallback接口的onLoginSuccess方法
        当用户登录成功时，创建联系人列表视图并显示
    */
    @Override
    public void onLoginSuccess() {
        // 确保 chatController 使用最新的 messageSender
        this.chatController = new ChatController(model, messageSender);
        this.chatController.setLogoutAction(this::onLogout);
        
        // 更新 MessageListener 中的 ChatController 引用
        if (messageListener != null) {
            messageListener.setChatController(chatController);
        }
        
        // 创建联系人列表视图
        contactListView = new ContactListView(chatController, model, model.getCurrentUser());
        java.net.Socket currentSocket = messageSender.getSocket();
        if (currentSocket != null && currentSocket.getInetAddress() != null) {
            contactListView.setConnectionInfo(
                currentSocket.getInetAddress().getHostAddress() + ":" + currentSocket.getPort()
            );
        }
        //引用面板
        chatController.setContactListView(contactListView);
        // 注册模型观察者
        model.addObserver(contactListView);
        
        // 初始化视图数据
        contactListView.updateUserList();
        contactListView.updateGroupList();
        contactListView.updateTeamList();
        
        // 显示联系人列表视图
        contactListView.setVisible(true);
        
        // 设置状态为在线
        contactListView.updateStatus("在线");
    }
    
    /*
        实现LoginCallback接口的onLogout方法
        当用户登出时，关闭联系人列表视图
    */
    public void onConnectionLost() {
        if (contactListView != null) contactListView.updateStatus("连接已断开，请重新登录");
        onLogout();
        if (loginController != null) loginController.onLoginFailure("连接中断，请重新登录");
    }

    @Override
    public void onLogout() {
        loginController.closeConnection();
        // 移除模型观察者
        if (contactListView != null) {
            contactListView.closeAllChatWindows();
            model.removeObserver(contactListView);
        }
        
        // 关闭联系人列表视图
        if (contactListView != null) {
            contactListView.dispose();
            contactListView = null;
        }
        
        model.clear();
        client.handler.FileMessageHandler.clearSession();
        client.view.TransferCenter.resetSession();
        ui.MessageNotification.clearAll();
        // 显示登录界面
        loginController.showLoginView();
    }
    
    /*
        启动客户端
    */
    public void start() {
        // 显示登录界面
        loginController.showLoginView();
    }
    
    /*
        设置消息监听器
    */
    public void setMessageListener(MessageListener messageListener) {
        this.messageListener = messageListener;
    }
} 