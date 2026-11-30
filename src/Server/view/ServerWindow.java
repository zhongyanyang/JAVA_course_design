package Server.view;

import Server.ServerEvents;
import ui.AppTheme;
import ui.Avatar;
import ui.PillLabel;
import ui.RoundedPanel;
import ui.Toast;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.Serial;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.text.BadLocationException;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * 服务器端现代监控台：响应式分栏布局、多网卡 IPv4 展示与一键复制、在线用户列表及分级彩色通信日志。
 */
public class ServerWindow extends JFrame implements ServerEvents {
    @Serial
    private static final long serialVersionUID = 8659545959675588211L;

    public static final int WIDTH = 1000;
    public static final int HEIGHT = 640;
    private static final int MAX_LOG_LINES = 5000;

    private JLabel onlineCountBigLabel;
    private PillLabel userCountBadge;
    private JLabel serverNameValue;
    private JLabel ipValue;
    private JLabel portValue;
    private JTextArea availableIpsArea;
    private String primaryIp = "127.0.0.1";

    private DefaultListModel<String> userListModel;
    private JList<String> userList;

    private JTextPane txtLog;
    private StyledDocument logDoc;
    private Style timeStyle;
    private JCheckBox autoScrollCheck;
    private int logLineCount = 0;

    public ServerWindow() {
        setTitle("聊天服务器监控台");
        setSize(WIDTH, HEIGHT);
        setMinimumSize(new Dimension(760, 480));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        setupComponents();
        loadAvailableIpv4Addresses();
    }

    private void setupComponents() {
        JPanel root = new JPanel(new BorderLayout(12, 0));
        root.setBackground(AppTheme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        root.add(createLeftColumn(), BorderLayout.WEST);
        root.add(createLogCard(), BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel createLeftColumn() {
        JPanel left = new JPanel(new BorderLayout(0, 12));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(300, 0));

        left.add(createStatusCard(), BorderLayout.NORTH);
        left.add(createUsersCard(), BorderLayout.CENTER);
        return left;
    }

    private JPanel createStatusCard() {
        RoundedPanel card = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 10));
        card.setBorderColor(AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // 顶部状态 + 大号在线数字
        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);

        PillLabel statusBadge = new PillLabel("\u25cf 服务运行中", AppTheme.SUCCESS_SOFT, new Color(0x06, 0x5F, 0x46));
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeWrap.setOpaque(false);
        badgeWrap.add(statusBadge);

        JPanel countBox = new JPanel();
        countBox.setOpaque(false);
        countBox.setLayout(new BoxLayout(countBox, BoxLayout.Y_AXIS));

        onlineCountBigLabel = new JLabel("0");
        onlineCountBigLabel.setFont(AppTheme.uiFont(Font.BOLD, 28f));
        onlineCountBigLabel.setForeground(AppTheme.ACCENT);
        onlineCountBigLabel.setAlignmentX(RIGHT_ALIGNMENT);

        JLabel countCap = new JLabel("当前在线");
        countCap.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        countCap.setForeground(AppTheme.TEXT_MUTED);
        countCap.setAlignmentX(RIGHT_ALIGNMENT);

        countBox.add(onlineCountBigLabel);
        countBox.add(countCap);

        topRow.add(badgeWrap, BorderLayout.WEST);
        topRow.add(countBox, BorderLayout.EAST);

        // 服务器参数表格
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 0, 3, 8);
        gbc.anchor = GridBagConstraints.WEST;

        serverNameValue = new JLabel("JAVA聊天");
        portValue = new JLabel("6688");
        ipValue = new JLabel(primaryIp);

        addParamRow(grid, gbc, 0, "服务名称", serverNameValue, null);
        addParamRow(grid, gbc, 1, "监听端口", portValue, null);

        JButton copyIpBtn = new JButton("复制");
        AppTheme.ghost(copyIpBtn);
        copyIpBtn.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        copyIpBtn.setForeground(AppTheme.ACCENT);
        copyIpBtn.setMargin(new Insets(2, 8, 2, 8));
        copyIpBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        copyIpBtn.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(primaryIp), null);
            Toast.show(this, "已复制 IP：" + primaryIp, Toast.Kind.SUCCESS);
        });
        addParamRow(grid, gbc, 2, "主 IP", ipValue, copyIpBtn);

        // 可用 IPv4 列表
        JPanel ipsPanel = new JPanel(new BorderLayout(0, 4));
        ipsPanel.setOpaque(false);
        ipsPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppTheme.BORDER));

        JLabel ipsTitle = new JLabel("可用局域网 IPv4 地址");
        ipsTitle.setFont(AppTheme.uiFont(Font.BOLD, 11.5f));
        ipsTitle.setForeground(AppTheme.TEXT_MUTED);
        ipsTitle.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        availableIpsArea = new JTextArea("正在检测网络接口...");
        availableIpsArea.setEditable(false);
        availableIpsArea.setOpaque(false);
        availableIpsArea.setFont(AppTheme.monoFont(Font.PLAIN, 11.5f));
        availableIpsArea.setForeground(AppTheme.TEXT_BODY);
        availableIpsArea.setLineWrap(true);

        ipsPanel.add(ipsTitle, BorderLayout.NORTH);
        ipsPanel.add(availableIpsArea, BorderLayout.CENTER);

        card.add(topRow, BorderLayout.NORTH);
        card.add(grid, BorderLayout.CENTER);
        card.add(ipsPanel, BorderLayout.SOUTH);
        return card;
    }

    private void addParamRow(JPanel grid, GridBagConstraints gbc, int row, String label,
                             JLabel valueLabel, JButton trailing) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        JLabel key = new JLabel(label);
        key.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        key.setForeground(AppTheme.TEXT_MUTED);
        grid.add(key, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        valueLabel.setFont(AppTheme.uiFont(Font.BOLD, 13f));
        valueLabel.setForeground(AppTheme.TEXT);
        grid.add(valueLabel, gbc);

        if (trailing != null) {
            gbc.gridx = 2;
            gbc.weightx = 0;
            gbc.fill = GridBagConstraints.NONE;
            gbc.insets = new Insets(3, 0, 3, 0);
            grid.add(trailing, gbc);
            gbc.insets = new Insets(3, 0, 3, 8);
        }
    }

    private JPanel createUsersCard() {
        RoundedPanel card = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 8));
        card.setBorderColor(AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("在线用户");
        title.setFont(AppTheme.uiFont(Font.BOLD, 14f));
        title.setForeground(AppTheme.TEXT);

        userCountBadge = new PillLabel("0 人", AppTheme.ACCENT_SOFT, AppTheme.ACCENT);
        header.add(title, BorderLayout.WEST);
        header.add(userCountBadge, BorderLayout.EAST);

        userListModel = new DefaultListModel<>();
        userList = new JList<>(userListModel);
        userList.setBackground(AppTheme.CARD);
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setFixedCellHeight(42);
        userList.setCellRenderer(new UserCellRenderer());

        JScrollPane scroll = new JScrollPane(userList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        card.add(header, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel createLogCard() {
        RoundedPanel card = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 10));
        card.setBorderColor(AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER),
            BorderFactory.createEmptyBorder(0, 0, 8, 0)
        ));

        JLabel title = new JLabel("通信日志");
        title.setFont(AppTheme.uiFont(Font.BOLD, 15f));
        title.setForeground(AppTheme.TEXT);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controls.setOpaque(false);

        autoScrollCheck = new JCheckBox("自动滚动", true);
        autoScrollCheck.setOpaque(false);
        autoScrollCheck.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        autoScrollCheck.setForeground(AppTheme.TEXT_BODY);

        JButton clearBtn = new JButton("清空");
        AppTheme.ghost(clearBtn);
        clearBtn.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        clearBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearBtn.addActionListener(e -> clearLog());

        controls.add(autoScrollCheck);
        controls.add(clearBtn);

        header.add(title, BorderLayout.WEST);
        header.add(controls, BorderLayout.EAST);

        txtLog = new JTextPane();
        txtLog.setEditable(false);
        txtLog.setBackground(new Color(0xF9, 0xFA, 0xFB));
        txtLog.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        logDoc = txtLog.getStyledDocument();

        timeStyle = txtLog.addStyle("time", null);
        StyleConstants.setFontFamily(timeStyle, AppTheme.monoFont(Font.PLAIN, 12f).getFamily());
        StyleConstants.setFontSize(timeStyle, 12);
        StyleConstants.setForeground(timeStyle, AppTheme.TEXT_MUTED);

        JScrollPane scrollPane = new JScrollPane(txtLog);
        scrollPane.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        card.add(header, BorderLayout.NORTH);
        card.add(scrollPane, BorderLayout.CENTER);
        return card;
    }

    private void loadAvailableIpv4Addresses() {
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() {
                List<String> ips = new ArrayList<>();
                try {
                    Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
                    while (ifaces != null && ifaces.hasMoreElements()) {
                        NetworkInterface nif = ifaces.nextElement();
                        if (!nif.isUp() || nif.isLoopback()) {
                            continue;
                        }
                        Enumeration<InetAddress> addrs = nif.getInetAddresses();
                        while (addrs.hasMoreElements()) {
                            InetAddress addr = addrs.nextElement();
                            if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                                ips.add(addr.getHostAddress() + " (" + nif.getDisplayName() + ")");
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
                if (ips.isEmpty()) {
                    ips.add("127.0.0.1 (仅本机回环)");
                }
                return ips;
            }

            @Override
            protected void done() {
                try {
                    List<String> ips = get();
                    availableIpsArea.setText(String.join("\n", ips));
                } catch (Exception e) {
                    availableIpsArea.setText(primaryIp);
                }
            }
        }.execute();
    }

    private Style styleForMessage(String message) {
        Color color = AppTheme.TEXT_BODY;
        if (message != null) {
            if (message.contains("失败") || message.contains("错误") || message.contains("异常") || message.contains("非法")) {
                color = AppTheme.DANGER;
            } else if (message.contains("登录成功") || message.contains("上线") || message.contains("已确立") || message.contains("LISTENING")) {
                color = AppTheme.SUCCESS;
            } else if (message.contains("离线") || message.contains("退出") || message.contains("中断") || message.contains("断开")) {
                color = AppTheme.WARNING;
            } else if (message.contains("文件") || message.contains("传输")) {
                color = AppTheme.ACCENT;
            } else if (message.contains("群") || message.contains("小组")) {
                color = AppTheme.PURPLE;
            }
        }
        String key = "msg-" + Integer.toHexString(color.getRGB());
        Style s = txtLog.getStyle(key);
        if (s == null) {
            s = txtLog.addStyle(key, null);
            StyleConstants.setFontFamily(s, AppTheme.uiFont(Font.PLAIN, 12.5f).getFamily());
            StyleConstants.setFontSize(s, 13);
            StyleConstants.setForeground(s, color);
        }
        return s;
    }

    @Override
    public void updateUserList(List<String> users) {
        SwingUtilities.invokeLater(() -> {
            userListModel.clear();
            int count = 0;
            if (users != null) {
                count = users.size();
                for (String u : users) {
                    userListModel.addElement(u);
                }
            }
            onlineCountBigLabel.setText(String.valueOf(count));
            userCountBadge.setText(count + " 人");
        });
    }

    @Override
    public void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            try {
                if (logLineCount >= MAX_LOG_LINES) {
                    String text = logDoc.getText(0, logDoc.getLength());
                    int firstNl = text.indexOf('\n');
                    if (firstNl >= 0) {
                        logDoc.remove(0, firstNl + 1);
                        logLineCount--;
                    }
                }
                String timestamp = new SimpleDateFormat("[yyyy-MM-dd HH:mm:ss] ").format(new Date());
                logDoc.insertString(logDoc.getLength(), timestamp, timeStyle);
                logDoc.insertString(logDoc.getLength(), (message == null ? "" : message) + "\n",
                    styleForMessage(message));
                logLineCount++;
                if (autoScrollCheck == null || autoScrollCheck.isSelected()) {
                    txtLog.setCaretPosition(logDoc.getLength());
                }
            } catch (BadLocationException e) {
                e.printStackTrace();
            }
        });
    }

    public void setServerInfo(String name, String ip, int port) {
        SwingUtilities.invokeLater(() -> {
            serverNameValue.setText(name == null ? "JAVA聊天" : name);
            primaryIp = (ip == null || ip.isEmpty()) ? "127.0.0.1" : ip;
            ipValue.setText(primaryIp);
            portValue.setText(String.valueOf(port));
        });
    }

    public void clearLog() {
        SwingUtilities.invokeLater(() -> {
            txtLog.setText("");
            logLineCount = 0;
        });
    }

    public void clearUserList() {
        SwingUtilities.invokeLater(() -> {
            userListModel.clear();
            onlineCountBigLabel.setText("0");
            userCountBadge.setText("0 人");
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            AppTheme.install();
            ServerWindow window = new ServerWindow();
            window.setVisible(true);
        });
    }

    private static final class UserCellRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            String user = (String) value;
            JPanel panel = new JPanel(new BorderLayout(8, 0));
            panel.setBackground(isSelected ? AppTheme.ACCENT_SOFT : AppTheme.CARD);
            panel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

            Avatar avatar = new Avatar(user, 28);
            avatar.setOnline(true);

            JLabel nameLabel = new JLabel(user);
            nameLabel.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
            nameLabel.setForeground(AppTheme.TEXT);

            panel.add(avatar, BorderLayout.WEST);
            panel.add(nameLabel, BorderLayout.CENTER);
            return panel;
        }
    }
}
