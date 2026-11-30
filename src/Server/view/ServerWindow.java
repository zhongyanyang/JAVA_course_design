package Server.view;

import Server.ServerEvents;
import client.view.UiTheme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.Serial;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class ServerWindow extends JFrame implements ServerEvents {
    public static final int WIDTH = 900;
    public static final int HEIGHT = 560;
    @Serial
    private static final long serialVersionUID = 8659545959675588211L;
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("'['yyyy-MM-dd HH:mm:ss']'");

    private final JTextField txtNumber = new JTextField("0 人");
    private final JTextField txtServerName = new JTextField("—");
    private final JTextField txtIP = new JTextField("—");
    private final JTextField txtPort = new JTextField("—");
    private final JTextPane txtLog = new JTextPane();
    private final JList<String> userList = new JList<>();
    private final CardLayout userCardLayout = new CardLayout();
    private final JPanel userCards = new JPanel(userCardLayout);
    private final JPanel serverParams;

    public JLabel UserPanel;
    public JPanel ServerInfo;

    public ServerWindow() {
        setTitle("多人聊天室 · 服务端");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(650, 390));
        setSize(WIDTH, HEIGHT);

        serverParams = createServerParams();
        ServerInfo = createServerInfoPanel();
        UserPanel = createUserPanel();

        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBackground(UiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));

        JPanel header = new JPanel(new BorderLayout(0, 12));
        header.setOpaque(false);
        header.add(UiTheme.label("服务端控制台", 27, Font.BOLD, UiTheme.TEXT), BorderLayout.NORTH);
        header.add(serverParams, BorderLayout.CENTER);
        root.add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(14, 0));
        content.setOpaque(false);
        content.add(ServerInfo, BorderLayout.CENTER);
        content.add(UserPanel, BorderLayout.EAST);
        root.add(content, BorderLayout.CENTER);

        setContentPane(root);
        setLocationRelativeTo(null);
    }

    private JPanel createServerInfoPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(UiTheme.SURFACE);
        panel.setBorder(UiTheme.outline(14, 14, 14, 14));
        panel.add(UiTheme.label("服务器日志", 16, Font.BOLD, UiTheme.TEXT), BorderLayout.NORTH);

        UiTheme.styleInput(txtLog);
        txtLog.setEditable(false);
        txtLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        txtLog.putClientProperty("JEditorPane.honorDisplayProperties", true);
        txtLog.getAccessibleContext().setAccessibleName("服务器日志");
        JScrollPane scrollPane = new JScrollPane(txtLog);
        UiTheme.styleScroll(scrollPane);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JLabel createUserPanel() {
        JLabel panel = new JLabel();
        panel.setLayout(new BorderLayout(0, 12));
        panel.setOpaque(true);
        panel.setBackground(UiTheme.SURFACE);
        panel.setBorder(UiTheme.outline(14, 14, 14, 14));
        panel.setPreferredSize(new Dimension(206, 200));
        panel.add(UiTheme.label("在线用户", 16, Font.BOLD, UiTheme.TEXT), BorderLayout.NORTH);

        JLabel empty = UiTheme.label("暂无在线用户", 13, Font.PLAIN, UiTheme.MUTED);
        empty.setHorizontalAlignment(SwingConstants.CENTER);
        userList.setFont(UiTheme.font(14, Font.PLAIN));
        userList.setBackground(UiTheme.SURFACE);
        userList.setForeground(UiTheme.TEXT);
        userList.setSelectionBackground(UiTheme.SURFACE_ALT);
        userList.setSelectionForeground(UiTheme.ACCENT);
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.getAccessibleContext().setAccessibleName("在线用户列表");
        DefaultListCellRenderer renderer = new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                JLabel row = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
                row.setBorder(BorderFactory.createEmptyBorder(7, 6, 7, 6));
                row.setToolTipText("用户 " + value);
                return row;
            }
        };
        renderer.putClientProperty("html.disable", true);
        userList.setCellRenderer(renderer);

        JScrollPane scrollPane = new JScrollPane(userList);
        UiTheme.styleScroll(scrollPane);
        userCards.setOpaque(false);
        userCards.add(empty, "empty");
        userCards.add(scrollPane, "users");
        panel.add(userCards, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createServerParams() {
        JPanel panel = new JPanel(new GridLayout(1, 4, 10, 0));
        panel.setOpaque(false);
        panel.add(createInfoCard("服务器名称", txtServerName));
        panel.add(createInfoCard("服务器地址", txtIP));
        panel.add(createInfoCard("监听端口", txtPort));
        panel.add(createInfoCard("在线人数", txtNumber));
        txtNumber.setForeground(UiTheme.ACCENT);
        return panel;
    }

    private JPanel createInfoCard(String name, JTextField value) {
        JPanel card = new JPanel(new BorderLayout(0, 5));
        card.setBackground(UiTheme.SURFACE);
        card.setBorder(UiTheme.outline(12, 14, 12, 14));

        JLabel label = UiTheme.label(name, 12, Font.BOLD, UiTheme.MUTED);
        label.setLabelFor(value);
        value.setEditable(false);
        value.setBorder(BorderFactory.createEmptyBorder());
        value.setOpaque(false);
        value.setFont(UiTheme.font(17, Font.BOLD));
        value.setForeground(UiTheme.TEXT);
        value.setCaretColor(UiTheme.ACCENT);
        value.setSelectionColor(UiTheme.ACCENT);
        value.setSelectedTextColor(UiTheme.ON_ACCENT);
        card.add(label, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    public JPanel getServerInfoPanel() {
        return ServerInfo;
    }

    public JLabel getUserPanel() {
        return UserPanel;
    }

    public JPanel getServerParam() {
        return serverParams;
    }

    @Override
    public void updateUserList(List<String> users) {
        String[] snapshot = users.toArray(new String[0]);
        SwingUtilities.invokeLater(() -> {
            userList.setListData(snapshot);
            txtNumber.setText(snapshot.length + " 人");
            userCardLayout.show(userCards, snapshot.length == 0 ? "empty" : "users");
        });
    }

    @Override
    public void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            StyledDocument document = txtLog.getStyledDocument();
            try {
                String timestamp = LocalDateTime.now().format(LOG_TIME);
                document.insertString(document.getLength(), timestamp + " " + message + "\n", null);
                txtLog.setCaretPosition(document.getLength());
            } catch (BadLocationException exception) {
                exception.printStackTrace();
            }
        });
    }

    public void setServerInfo(String name, String ip, int port) {
        SwingUtilities.invokeLater(() -> {
            txtServerName.setText(name);
            txtIP.setText(ip);
            txtPort.setText(String.valueOf(port));
        });
    }

    public void clearLog() {
        SwingUtilities.invokeLater(() -> txtLog.setText(""));
    }

    public void clearUserList() {
        updateUserList(List.of());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ServerWindow().setVisible(true));
    }
}
