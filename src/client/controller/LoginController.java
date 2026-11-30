package client.controller;

import java.io.IOException;
import java.net.Socket;
import java.net.InetSocketAddress;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.util.concurrent.atomic.AtomicBoolean;

import client.MessageSender;
import client.MessageListener;
import client.model.ClientModel;
import client.view.LoginView;
import info.Login_info;
import info.Reg_info;
import info.encap_info;
import io.IOStream;

/*
    登录控制器，处理用户登录和注册相关的业务逻辑
*/
public class LoginController {
    private ClientModel model;
    private LoginView loginView;
    private LoginCallback loginCallback;
    private MessageSender messageSender;
    private MessageListener activeListener;
    private final AtomicBoolean connecting = new AtomicBoolean();

    /*
        构造函数
    */
    public LoginController(ClientModel model, MessageSender messageSender) {
        this.model = model;
        this.messageSender = messageSender;
    }

    /*
        设置登录视图
    */
    public void setLoginView(LoginView loginView) {
        this.loginView = loginView;
    }
    
    /*
        设置登录回调
    */
    public void setLoginCallback(LoginCallback callback) {
        this.loginCallback = callback;
    }

    /*
        显示登录视图
    */
    public void showLoginView() {
        if (loginView == null) {
            loginView = new LoginView(this);
        }
        loginView.resetLoginForm();
        loginView.resetRegisterForm();
        loginView.setVisible(true);
    }

    /*
        处理用户登录请求（指定服务器地址和端口号）
    */
    public void login(String server, int port, String username, String password) {
        // 输入验证
        if (username == null || username.trim().isEmpty()) {
            loginView.showError("用户名不能为空");
            return;
        }
        if (password == null || password.isEmpty()) {
            loginView.showError("密码不能为空");
            return;
        }
        
        connectAndAuthenticate(server, port, username, password, false);
    }
    
    /*
        处理用户登录请求（使用默认服务器）
    */
    public void login(String username, String password) {
        // 使用默认服务器地址和端口号
        login("localhost", 6688, username, password);
    }

    /*
        处理用户注册请求（指定服务器地址和端口号）
    */
    public void register(String server, int port, String username, String password, String confirmPassword) {
        // 输入验证
        if (username == null || username.trim().isEmpty()) {
            loginView.showError("用户名不能为空");
            return;
        }
        if (password == null || password.isEmpty()) {
            loginView.showError("密码不能为空");
            return;
        }
        
        // 新加了重复输入密码功能
        if (!password.equals(confirmPassword)) {
            loginView.showError("两次输入的密码不一致");
            return;
        }
        
        connectAndAuthenticate(server, port, username, password, true);
    }
    
    /*
        处理用户注册请求（使用默认服务器）
    */
    public void register(String username, String password, String confirmPassword) {
        // 使用默认服务器地址和端口号
        register("localhost", 6688, username, password, confirmPassword);
    }

    /** Connect on a worker; publish all model/view changes on Swing's EDT. */
    private void connectAndAuthenticate(String host, int port, String username, String password, boolean registration) {
        if (!connecting.compareAndSet(false, true)) return;
        if (registration) loginView.showRegisterInProgress(); else loginView.showLoginInProgress();
        new SwingWorker<Void, Void>() {
            private Socket connected;
            @Override protected Void doInBackground() throws Exception {
                connected = new Socket();
                try {
                    connected.connect(new InetSocketAddress(host, port), 5000);
                    connected.setTcpNoDelay(true);
                    SwingUtilities.invokeAndWait(() -> {
                        closeConnection();
                        model.clear();
                        messageSender.setSocket(connected);
                        activeListener = new MessageListener(connected, model, LoginController.this, null, null);
                        activeListener.setMessageSender(messageSender);
                        if (loginCallback instanceof client.Client)
                            ((client.Client) loginCallback).setMessageListener(activeListener);
                        activeListener.start();
                    });
                    boolean sent = registration ? messageSender.sendRegisterRequest(username, password)
                                                : messageSender.sendLoginRequest(username, password);
                    if (!sent) throw new IOException("发送请求失败");
                    return null;
                } catch (Exception e) {
                    IOStream.close(connected);
                    throw e;
                }
            }
            @Override protected void done() {
                connecting.set(false);
                try { get(); }
                catch (Exception e) {
                    if (messageSender.getSocket() == connected) closeConnection();
                    String reason = e.getCause() == null ? e.getMessage() : e.getCause().getMessage();
                    if (registration) onRegisterFailure("无法连接到服务器：" + reason);
                    else onLoginFailure("无法连接到服务器：" + reason);
                }
            }
        }.execute();
    }

    public void closeConnection() {
        if (activeListener != null) { activeListener.stopListening(); activeListener = null; }
        messageSender.setSocket(null);
    }

    /*
        登录成功回调
    */
    public void onLoginSuccess() {
        connecting.set(false);
        // 添加一个标志，防止重复处理登录成功事件
        if (loginView != null && loginView.isVisible()) {
            // 隐藏登录视图
            loginView.dispose();
            
            // 通知Client类处理登录成功事件
            if (loginCallback != null) {
                loginCallback.onLoginSuccess();
            }
        }
    }

    /*
        登录失败回调
    */
    public void onLoginFailure(String errorMessage) {
        connecting.set(false);
        if (loginView != null) {
            loginView.showError(errorMessage);
            loginView.resetLoginForm();
        }
    }

    /*
        注册成功回调
    */
    public void onRegisterSuccess(String username) {
        connecting.set(false);
        if (loginView != null) {
            loginView.resetRegisterForm();
            loginView.resetLoginForm();
            loginView.showMessage("注册成功，请使用新账号登录");
            loginView.switchToLoginPanel();
            loginView.setUsername(username);
        }
    }

    /*
        注册失败回调
    */
    public void onRegisterFailure(String errorMessage) {
        connecting.set(false);
        if (loginView != null) {
            loginView.showError(errorMessage);
            loginView.resetRegisterForm();
        }
    }

    /*
        登出回调
    */
    public void onConnectionLost() {
        if (loginCallback instanceof client.Client) ((client.Client) loginCallback).onConnectionLost();
        else onLoginFailure("连接中断，请重新登录");
    }

    public void onLogout() {
        if (loginCallback != null) loginCallback.onLogout();
        else { closeConnection(); model.clear(); showLoginView(); }
    }
    
    /*
        切换到注册面板
    */
    public void switchToRegister() {
        if (loginView != null) {
            loginView.switchToRegisterPanel();
        }
    }
    
    /*
        切换到登录面板
    */
    public void switchToLogin() {
        if (loginView != null) {
            loginView.switchToLoginPanel();
        }
    }

    /*
        登录回调接口，用于通知Client类处理登录相关事件
    */
    public interface LoginCallback {
        /*
            登录成功回调
        */
        void onLoginSuccess();
        
        /*
            登出回调
        */
        void onLogout();
    }
} 