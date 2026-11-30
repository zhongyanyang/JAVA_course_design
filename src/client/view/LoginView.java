package client.view;

import client.controller.LoginController;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;

public class LoginView extends JFrame {
    private static final long serialVersionUID = 1L;

    private final LoginController controller;
    private final JPanel formPanel = new JPanel(new BorderLayout());
    private final JPanel loginForm;
    private final JPanel registerForm;
    private final JLabel formTitle = UiTheme.label("登录", 30, Font.BOLD, UiTheme.TEXT);
    private final JTextField serverField = new JTextField("localhost", 16);
    private final JTextField portField = new JTextField("6688", 6);
    private final JTextField usernameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JTextField regUsernameField = new JTextField(20);
    private final JPasswordField regPasswordField = new JPasswordField(20);
    private final JPasswordField regConfirmPasswordField = new JPasswordField(20);
    private final JButton loginButton = UiTheme.button("登录", true);
    private final JButton switchToRegisterButton = UiTheme.button("注册账号", false);
    private final JButton registerButton = UiTheme.button("注册账号", true);
    private final JButton switchToLoginButton = UiTheme.button("返回登录", false);
    private final JTextArea status = new JTextArea(2, 1);

    public LoginView(LoginController controller) {
        this.controller = controller;
        loginForm = createForm(false);
        registerForm = createForm(true);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setContentPane(createContent());
        setResizable(false);
        showForm(false);
        setLocationRelativeTo(null);
        controller.setLoginView(this);
    }

    private JPanel createContent() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(22, 22, 22, 22));

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(UiTheme.SURFACE);
        panel.setBorder(UiTheme.outline(22, 24, 18, 24));
        panel.add(UiTheme.label("多人聊天室", 13, Font.BOLD, UiTheme.ACCENT));
        panel.add(Box.createVerticalStrut(4));
        panel.add(formTitle);
        panel.add(Box.createVerticalStrut(20));

        JPanel endpoint = new JPanel(new BorderLayout(12, 0));
        endpoint.setOpaque(false);
        endpoint.setAlignmentX(LEFT_ALIGNMENT);
        endpoint.add(field("服务器地址", serverField), BorderLayout.CENTER);
        endpoint.add(field("端口", portField), BorderLayout.EAST);
        endpoint.setMaximumSize(new Dimension(Integer.MAX_VALUE, endpoint.getPreferredSize().height));
        panel.add(endpoint);
        panel.add(Box.createVerticalStrut(16));

        formPanel.setOpaque(false);
        formPanel.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(formPanel);
        panel.add(Box.createVerticalStrut(12));

        status.setAlignmentX(LEFT_ALIGNMENT);
        status.setFont(UiTheme.font(13, Font.PLAIN));
        status.setForeground(UiTheme.MUTED);
        status.setOpaque(false);
        status.setEditable(false);
        status.setFocusable(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.getAccessibleContext().setAccessibleName("登录和注册状态");
        panel.add(status);

        root.add(panel, BorderLayout.CENTER);
        return root;
    }

    private JPanel createForm(boolean register) {
        JPanel form = new JPanel(new BorderLayout(0, 18));
        form.setOpaque(false);
        JPanel fields = new JPanel();
        fields.setOpaque(false);
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        fields.add(field("用户名", register ? regUsernameField : usernameField));
        fields.add(Box.createVerticalStrut(10));
        fields.add(field("密码", register ? regPasswordField : passwordField));
        if (register) {
            fields.add(Box.createVerticalStrut(10));
            fields.add(field("确认密码", regConfirmPasswordField));
        }
        form.add(fields, BorderLayout.CENTER);

        JButton primary = register ? registerButton : loginButton;
        JButton secondary = register ? switchToLoginButton : switchToRegisterButton;
        primary.addActionListener(event -> authenticate(register));
        secondary.addActionListener(event -> {
            status.setText("");
            if (register) {
                controller.switchToLogin();
            } else {
                controller.switchToRegister();
            }
        });
        JPanel actions = new JPanel(new GridLayout(1, 2, 10, 0));
        actions.setOpaque(false);
        actions.add(primary);
        actions.add(secondary);
        form.add(actions, BorderLayout.SOUTH);
        return form;
    }

    private JPanel field(String text, JTextField input) {
        UiTheme.styleInput(input);
        JLabel label = UiTheme.label(text, 13, Font.BOLD, UiTheme.MUTED);
        label.setLabelFor(input);

        JPanel field = new JPanel(new BorderLayout(0, 5));
        field.setOpaque(false);
        field.setAlignmentX(LEFT_ALIGNMENT);
        field.add(label, BorderLayout.NORTH);
        field.add(input, BorderLayout.CENTER);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, field.getPreferredSize().height));
        return field;
    }

    private void authenticate(boolean register) {
        String server = serverField.getText().trim();
        if (server.isEmpty()) {
            showError("请输入服务器地址");
            serverField.requestFocusInWindow();
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException exception) {
            showError("请输入有效的端口号");
            portField.requestFocusInWindow();
            return;
        }
        if (port <= 0 || port > 65535) {
            showError("端口号必须在 1–65535 之间");
            portField.requestFocusInWindow();
            return;
        }

        if (register) {
            controller.register(server, port, regUsernameField.getText(),
                    new String(regPasswordField.getPassword()), new String(regConfirmPasswordField.getPassword()));
        } else {
            controller.login(server, port, usernameField.getText(), new String(passwordField.getPassword()));
        }
    }

    private void showForm(boolean register) {
        formPanel.removeAll();
        formPanel.add(register ? registerForm : loginForm, BorderLayout.CENTER);
        String title = register ? "注册账号" : "登录";
        setTitle("多人聊天室 · " + title);
        formTitle.setText(title);
        getRootPane().setDefaultButton(register ? registerButton : loginButton);
        pack();
        JTextField username = register ? regUsernameField : usernameField;
        SwingUtilities.invokeLater(username::requestFocusInWindow);
    }

    public void switchToLoginPanel() {
        SwingUtilities.invokeLater(() -> showForm(false));
    }

    public void switchToRegisterPanel() {
        SwingUtilities.invokeLater(() -> showForm(true));
    }

    public void showError(String message) {
        SwingUtilities.invokeLater(() -> setStatus(message, UiTheme.DANGER));
    }

    public void showMessage(String message) {
        SwingUtilities.invokeLater(() -> setStatus(message, UiTheme.SUCCESS));
    }

    private void setStatus(String message, Color color) {
        status.setForeground(color);
        status.setText(message);
    }

    public void showLoginInProgress() {
        SwingUtilities.invokeLater(() -> {
            loginButton.setEnabled(false);
            switchToRegisterButton.setEnabled(false);
            setStatus("正在登录…", UiTheme.ACCENT);
        });
    }

    public void showRegisterInProgress() {
        SwingUtilities.invokeLater(() -> {
            registerButton.setEnabled(false);
            switchToLoginButton.setEnabled(false);
            setStatus("正在注册…", UiTheme.ACCENT);
        });
    }

    public void resetLoginForm() {
        SwingUtilities.invokeLater(() -> {
            loginButton.setEnabled(true);
            switchToRegisterButton.setEnabled(true);
            passwordField.setText("");
        });
    }

    public void resetRegisterForm() {
        SwingUtilities.invokeLater(() -> {
            registerButton.setEnabled(true);
            switchToLoginButton.setEnabled(true);
            regPasswordField.setText("");
            regConfirmPasswordField.setText("");
        });
    }

    public void setUsername(String username) {
        SwingUtilities.invokeLater(() -> usernameField.setText(username));
    }
}
