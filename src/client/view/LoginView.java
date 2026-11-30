package client.view;

import client.controller.LoginController;
import com.formdev.flatlaf.FlatClientProperties;
import ui.AppTheme;
import ui.RoundedPanel;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * 登录与注册界面：共享服务器地址与端口，统一品牌头图与圆角表单卡片。
 */
public class LoginView extends JFrame {
    private static final long serialVersionUID = 1L;

    private final LoginController controller;

    private JPanel cardPanel;
    private CardLayout cardLayout;

    // 共享服务器配置输入框
    private JTextField serverField;
    private JTextField portField;

    // 登录面板组件
    private JPanel loginPanel;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JButton loginButton;
    private JButton switchToRegisterButton;
    private JLabel statusLabel;
    private RoundedPanel statusBanner;

    // 注册面板组件
    private JPanel registerPanel;
    private JTextField regUsernameField;
    private JPasswordField regPasswordField;
    private JPasswordField regConfirmPasswordField;
    private JButton registerButton;
    private JButton switchToLoginButton;
    private JLabel regStatusLabel;
    private RoundedPanel regStatusBanner;

    public LoginView(LoginController controller) {
        this.controller = controller;

        setTitle("多人聊天室 - 登录");
        setSize(420, 620);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setLocationRelativeTo(null);

        initComponents();
        controller.setLoginView(this);
        if (getRootPane() != null) {
            getRootPane().setDefaultButton(loginButton);
        }
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(AppTheme.BG);

        root.add(createBrandHeader(), BorderLayout.NORTH);

        JPanel bodyWrapper = new JPanel(new BorderLayout());
        bodyWrapper.setOpaque(false);
        bodyWrapper.setBorder(BorderFactory.createEmptyBorder(18, 22, 22, 22));

        RoundedPanel cardContainer = new RoundedPanel(16, AppTheme.CARD, new BorderLayout(0, 12));
        cardContainer.setBorderColor(AppTheme.BORDER);
        cardContainer.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        cardContainer.add(createSharedServerBar(), BorderLayout.NORTH);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);
        cardPanel.setOpaque(false);

        initLoginPanel();
        initRegisterPanel();

        cardPanel.add(loginPanel, "login");
        cardPanel.add(registerPanel, "register");
        cardLayout.show(cardPanel, "login");

        cardContainer.add(cardPanel, BorderLayout.CENTER);
        bodyWrapper.add(cardContainer, BorderLayout.CENTER);
        root.add(bodyWrapper, BorderLayout.CENTER);

        setContentPane(root);
    }

    private JPanel createBrandHeader() {
        JPanel header = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    GradientPaint gp = new GradientPaint(
                        0, 0, AppTheme.ACCENT,
                        getWidth(), getHeight(), new Color(0x3B, 0x82, 0xF6)
                    );
                    g2.setPaint(gp);
                    g2.fillRect(0, 0, getWidth(), getHeight());

                    // 装饰性半透明圆环
                    g2.setColor(new Color(255, 255, 255, 22));
                    g2.fillOval(getWidth() - 120, -40, 160, 160);
                    g2.fillOval(-50, getHeight() - 70, 130, 130);
                } finally {
                    g2.dispose();
                }
            }
        };
        header.setPreferredSize(new Dimension(420, 145));
        header.setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JPanel iconWrap = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(255, 255, 255, 45));
                    g2.fillRoundRect(0, 0, 44, 44, 14, 14);
                    g2.setColor(Color.WHITE);
                    g2.fillRoundRect(9, 11, 26, 18, 8, 8);
                    int[] px = {14, 14, 21};
                    int[] py = {27, 34, 27};
                    g2.fillPolygon(px, py, 3);
                } finally {
                    g2.dispose();
                }
            }
        };
        iconWrap.setOpaque(false);
        iconWrap.setPreferredSize(new Dimension(44, 44));
        iconWrap.setMaximumSize(new Dimension(44, 44));
        iconWrap.setAlignmentX(CENTER_ALIGNMENT);

        JLabel title = new JLabel("多人网络聊天室", SwingConstants.CENTER);
        title.setFont(AppTheme.uiFont(Font.BOLD, 22f));
        title.setForeground(Color.WHITE);
        title.setAlignmentX(CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel("Java Socket · 服务器中转 · 实验四", SwingConstants.CENTER);
        subtitle.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        subtitle.setForeground(new Color(255, 255, 255, 215));
        subtitle.setAlignmentX(CENTER_ALIGNMENT);

        center.add(iconWrap);
        center.add(Box.createVerticalStrut(10));
        center.add(title);
        center.add(Box.createVerticalStrut(4));
        center.add(subtitle);
        header.add(center, BorderLayout.CENTER);
        return header;
    }

    private JPanel createSharedServerBar() {
        JPanel bar = new JPanel(new GridBagLayout());
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER),
            BorderFactory.createEmptyBorder(0, 0, 10, 0)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridy = 0;

        JLabel serverLbl = new JLabel("服务器地址");
        serverLbl.setFont(AppTheme.uiFont(Font.BOLD, 11.5f));
        serverLbl.setForeground(AppTheme.TEXT_MUTED);
        gbc.gridx = 0;
        gbc.weightx = 0.75;
        gbc.insets = new Insets(0, 0, 4, 8);
        bar.add(serverLbl, gbc);

        JLabel portLbl = new JLabel("端口");
        portLbl.setFont(AppTheme.uiFont(Font.BOLD, 11.5f));
        portLbl.setForeground(AppTheme.TEXT_MUTED);
        gbc.gridx = 1;
        gbc.weightx = 0.25;
        gbc.insets = new Insets(0, 0, 4, 0);
        bar.add(portLbl, gbc);

        gbc.gridy = 1;
        serverField = new JTextField("localhost");
        serverField.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        serverField.setPreferredSize(new Dimension(0, 34));
        AppTheme.placeholder(serverField, "例如 127.0.0.1");
        gbc.gridx = 0;
        gbc.weightx = 0.75;
        gbc.insets = new Insets(0, 0, 0, 8);
        bar.add(serverField, gbc);

        portField = new JTextField("6688");
        portField.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        portField.setPreferredSize(new Dimension(0, 34));
        AppTheme.placeholder(portField, "6688");
        gbc.gridx = 1;
        gbc.weightx = 0.25;
        gbc.insets = new Insets(0, 0, 0, 0);
        bar.add(portField, gbc);

        return bar;
    }

    private void initLoginPanel() {
        loginPanel = new JPanel();
        loginPanel.setOpaque(false);
        loginPanel.setLayout(new BoxLayout(loginPanel, BoxLayout.Y_AXIS));

        JLabel heading = new JLabel("登录账号");
        heading.setFont(AppTheme.uiFont(Font.BOLD, 17f));
        heading.setForeground(AppTheme.TEXT);
        heading.setAlignmentX(LEFT_ALIGNMENT);

        JLabel userLbl = createFieldLabel("用户名");
        usernameField = new JTextField();
        styleInput(usernameField, "请输入用户名");
        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());

        JLabel passLbl = createFieldLabel("密码");
        passwordField = new JPasswordField();
        stylePassword(passwordField, "请输入密码");
        passwordField.addActionListener(e -> loginButton.doClick());

        statusBanner = createStatusBanner();
        statusLabel = createBannerLabel();
        statusBanner.add(statusLabel, BorderLayout.CENTER);
        statusBanner.setVisible(false);

        loginButton = new JButton("登 录");
        AppTheme.primary(loginButton);
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        loginButton.setPreferredSize(new Dimension(0, 40));
        loginButton.setAlignmentX(LEFT_ALIGNMENT);
        loginButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        loginButton.addActionListener(e -> submitLogin());

        JPanel switchRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        switchRow.setOpaque(false);
        switchRow.setAlignmentX(LEFT_ALIGNMENT);
        switchRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        switchToRegisterButton = new JButton("还没有账号？立即注册");
        AppTheme.ghost(switchToRegisterButton);
        switchToRegisterButton.setForeground(AppTheme.ACCENT);
        switchToRegisterButton.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        switchToRegisterButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        switchToRegisterButton.addActionListener(e -> controller.switchToRegister());
        switchRow.add(switchToRegisterButton);

        loginPanel.add(heading);
        loginPanel.add(Box.createVerticalStrut(12));
        loginPanel.add(userLbl);
        loginPanel.add(Box.createVerticalStrut(4));
        loginPanel.add(usernameField);
        loginPanel.add(Box.createVerticalStrut(10));
        loginPanel.add(passLbl);
        loginPanel.add(Box.createVerticalStrut(4));
        loginPanel.add(passwordField);
        loginPanel.add(Box.createVerticalStrut(12));
        loginPanel.add(statusBanner);
        loginPanel.add(Box.createVerticalGlue());
        loginPanel.add(loginButton);
        loginPanel.add(Box.createVerticalStrut(8));
        loginPanel.add(switchRow);
    }

    private void initRegisterPanel() {
        registerPanel = new JPanel();
        registerPanel.setOpaque(false);
        registerPanel.setLayout(new BoxLayout(registerPanel, BoxLayout.Y_AXIS));

        JLabel heading = new JLabel("创建新账号");
        heading.setFont(AppTheme.uiFont(Font.BOLD, 17f));
        heading.setForeground(AppTheme.TEXT);
        heading.setAlignmentX(LEFT_ALIGNMENT);

        JLabel userLbl = createFieldLabel("用户名");
        regUsernameField = new JTextField();
        styleInput(regUsernameField, "设置用户名");
        regUsernameField.addActionListener(e -> regPasswordField.requestFocusInWindow());

        JLabel passLbl = createFieldLabel("密码");
        regPasswordField = new JPasswordField();
        stylePassword(regPasswordField, "请输入密码");
        regPasswordField.addActionListener(e -> regConfirmPasswordField.requestFocusInWindow());

        JLabel confirmLbl = createFieldLabel("确认密码");
        regConfirmPasswordField = new JPasswordField();
        stylePassword(regConfirmPasswordField, "再次输入密码");
        regConfirmPasswordField.addActionListener(e -> registerButton.doClick());

        regStatusBanner = createStatusBanner();
        regStatusLabel = createBannerLabel();
        regStatusBanner.add(regStatusLabel, BorderLayout.CENTER);
        regStatusBanner.setVisible(false);

        registerButton = new JButton("注 册");
        AppTheme.primary(registerButton);
        registerButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        registerButton.setPreferredSize(new Dimension(0, 40));
        registerButton.setAlignmentX(LEFT_ALIGNMENT);
        registerButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        registerButton.addActionListener(e -> submitRegister());

        JPanel switchRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        switchRow.setOpaque(false);
        switchRow.setAlignmentX(LEFT_ALIGNMENT);
        switchRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        switchToLoginButton = new JButton("已有账号？返回登录");
        AppTheme.ghost(switchToLoginButton);
        switchToLoginButton.setForeground(AppTheme.ACCENT);
        switchToLoginButton.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        switchToLoginButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        switchToLoginButton.addActionListener(e -> controller.switchToLogin());
        switchRow.add(switchToLoginButton);

        registerPanel.add(heading);
        registerPanel.add(Box.createVerticalStrut(8));
        registerPanel.add(userLbl);
        registerPanel.add(Box.createVerticalStrut(4));
        registerPanel.add(regUsernameField);
        registerPanel.add(Box.createVerticalStrut(8));
        registerPanel.add(passLbl);
        registerPanel.add(Box.createVerticalStrut(4));
        registerPanel.add(regPasswordField);
        registerPanel.add(Box.createVerticalStrut(8));
        registerPanel.add(confirmLbl);
        registerPanel.add(Box.createVerticalStrut(4));
        registerPanel.add(regConfirmPasswordField);
        registerPanel.add(Box.createVerticalStrut(10));
        registerPanel.add(regStatusBanner);
        registerPanel.add(Box.createVerticalGlue());
        registerPanel.add(registerButton);
        registerPanel.add(Box.createVerticalStrut(6));
        registerPanel.add(switchRow);
    }

    private JLabel createFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(AppTheme.uiFont(Font.BOLD, 12f));
        label.setForeground(AppTheme.TEXT_BODY);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private void styleInput(JTextField field, String placeholder) {
        field.setFont(AppTheme.uiFont(Font.PLAIN, 13.5f));
        field.setPreferredSize(new Dimension(0, 36));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        field.setAlignmentX(LEFT_ALIGNMENT);
        AppTheme.placeholder(field, placeholder);
    }

    private void stylePassword(JPasswordField field, String placeholder) {
        styleInput(field, placeholder);
        field.putClientProperty(FlatClientProperties.STYLE, "showRevealButton:true");
    }

    private RoundedPanel createStatusBanner() {
        RoundedPanel banner = new RoundedPanel(10, AppTheme.DANGER_SOFT, new BorderLayout());
        banner.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        banner.setAlignmentX(LEFT_ALIGNMENT);
        banner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        return banner;
    }

    private JLabel createBannerLabel() {
        JLabel label = new JLabel("", SwingConstants.LEFT);
        label.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
        return label;
    }

    private Integer parseValidatedPort() {
        String server = serverField.getText().trim();
        if (server.isEmpty()) {
            showError("请输入服务器地址");
            return null;
        }
        String portStr = portField.getText().trim();
        try {
            int port = Integer.parseInt(portStr);
            if (port <= 0 || port > 65535) {
                showError("端口号必须在1-65535之间");
                return null;
            }
            return port;
        } catch (NumberFormatException ex) {
            showError("请输入有效的端口号");
            return null;
        }
    }

    private void submitLogin() {
        Integer port = parseValidatedPort();
        if (port == null) {
            return;
        }
        controller.login(serverField.getText().trim(), port,
            usernameField.getText(), new String(passwordField.getPassword()));
    }

    private void submitRegister() {
        Integer port = parseValidatedPort();
        if (port == null) {
            return;
        }
        controller.register(serverField.getText().trim(), port,
            regUsernameField.getText(),
            new String(regPasswordField.getPassword()),
            new String(regConfirmPasswordField.getPassword()));
    }

    private void updateBanner(RoundedPanel banner, JLabel label, String text, Color bg, Color fg) {
        if (text == null || text.isEmpty()) {
            label.setText("");
            banner.setVisible(false);
        } else {
            banner.setBg(bg);
            label.setForeground(fg);
            label.setText(text);
            banner.setVisible(true);
        }
        banner.revalidate();
        banner.repaint();
    }

    private void onEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    public void switchToLoginPanel() {
        onEdt(() -> {
            cardLayout.show(cardPanel, "login");
            setTitle("多人聊天室 - 登录");
            if (getRootPane() != null) {
                getRootPane().setDefaultButton(loginButton);
            }
            updateBanner(regStatusBanner, regStatusLabel, "", AppTheme.DANGER_SOFT, AppTheme.DANGER);
        });
    }

    public void switchToRegisterPanel() {
        onEdt(() -> {
            cardLayout.show(cardPanel, "register");
            setTitle("多人聊天室 - 注册");
            if (getRootPane() != null) {
                getRootPane().setDefaultButton(registerButton);
            }
            updateBanner(statusBanner, statusLabel, "", AppTheme.DANGER_SOFT, AppTheme.DANGER);
        });
    }

    public void showError(String message) {
        onEdt(() -> {
            if (isLoginPanelShowing()) {
                updateBanner(statusBanner, statusLabel, message, AppTheme.DANGER_SOFT, AppTheme.DANGER);
            } else {
                updateBanner(regStatusBanner, regStatusLabel, message, AppTheme.DANGER_SOFT, AppTheme.DANGER);
            }
        });
    }

    public void showMessage(String message) {
        onEdt(() -> {
            Color okFg = new Color(0x06, 0x5F, 0x46);
            if (isLoginPanelShowing()) {
                updateBanner(statusBanner, statusLabel, message, AppTheme.SUCCESS_SOFT, okFg);
            } else {
                updateBanner(regStatusBanner, regStatusLabel, message, AppTheme.SUCCESS_SOFT, okFg);
            }
        });
    }

    private boolean isLoginPanelShowing() {
        return loginPanel.isVisible();
    }

    public void showLoginInProgress() {
        onEdt(() -> {
            loginButton.setEnabled(false);
            switchToRegisterButton.setEnabled(false);
            updateBanner(statusBanner, statusLabel, "正在连接并登录...", AppTheme.ACCENT_SOFT, AppTheme.ACCENT);
        });
    }

    public void showRegisterInProgress() {
        onEdt(() -> {
            registerButton.setEnabled(false);
            switchToLoginButton.setEnabled(false);
            updateBanner(regStatusBanner, regStatusLabel, "正在连接并注册...", AppTheme.ACCENT_SOFT, AppTheme.ACCENT);
        });
    }

    public void resetLoginForm() {
        onEdt(() -> {
            loginButton.setEnabled(true);
            switchToRegisterButton.setEnabled(true);
            passwordField.setText("");
        });
    }

    public void resetRegisterForm() {
        onEdt(() -> {
            registerButton.setEnabled(true);
            switchToLoginButton.setEnabled(true);
            regPasswordField.setText("");
            regConfirmPasswordField.setText("");
        });
    }

    public void setUsername(String username) {
        onEdt(() -> usernameField.setText(username));
    }
}
