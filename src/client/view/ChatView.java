package client.view;

import client.controller.ChatController;
import client.controller.VoiceCallController;
import client.model.ClientModel;
import client.model.ClientModel.ModelObserver;
import client.model.ClientModel.UpdateType;
import client.view.chat.MessageListPanel;
import info.Chat_info;
import info.Group_info;
import info.Org_info;
import ui.AppTheme;
import ui.Avatar;
import ui.RoundedPanel;
import ui.Toast;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.DefaultEditorKit;

/**
 * 聊天窗口：现代气泡消息流、内联图片与文件卡片、多行输入、私聊实时在线状态与群成员侧栏。
 */
public class ChatView extends JFrame implements ModelObserver {
    private static final long serialVersionUID = 1L;

    private static final Pattern HISTORY_LINE_PATTERN =
        Pattern.compile("^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})\\|([^|]*)\\|(.*)$");
    private static final DateTimeFormatter SHORT_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ChatController controller;
    private final ClientModel model;
    private final VoiceCallController voiceCallController;

    private final boolean isGroupChat;
    private final boolean isTeamChat;
    private final String targetId;
    private final String targetName;
    private final String baseTitle;

    private Avatar headerAvatar;
    private JLabel headerSubtitleLabel;
    private JButton toggleMembersButton;
    private JPanel memberSidebar;
    private JLabel memberHeaderLabel;
    private DefaultListModel<String> memberListModel;
    private JList<String> memberList;

    private MessageListPanel messageListPanel;
    private JTextArea messageInput;
    private JButton sendButton;
    private JButton sendFileButton;
    private JButton sendImageButton;
    private JButton voiceCallButton;
    private JLabel statusLabel;

    private boolean loadingHistory = true;
    private final List<Chat_info> pendingLive = new ArrayList<>();

    public ChatView(ChatController controller, ClientModel model, boolean isGroupChat,
                    String targetId, String targetName, boolean isTeamChat) {
        this.controller = controller;
        this.model = model;
        this.isGroupChat = isGroupChat;
        this.targetId = targetId;
        this.targetName = targetName;
        this.voiceCallController = controller.getVoiceCallController();
        this.isTeamChat = isTeamChat;
        this.baseTitle = isTeamChat ? "小组: " + targetName
            : (isGroupChat ? "群聊: " + targetName : "与 " + targetName + " 聊天");

        setTitle(baseTitle);
        setSize(isGroupChat ? 880 : 740, 620);
        setMinimumSize(new Dimension(560, 440));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);

        initComponents();

        model.addObserver(this);
        controller.setChatView(this);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent e) {
                markCurrentChatRead();
                setTitle(baseTitle);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                model.removeObserver(ChatView.this);
                controller.removeChatView(ChatView.this);
            }
        });

        refreshPresenceAndMembers();
        loadChatHistory();
    }

    private void markCurrentChatRead() {
        if (isTeamChat) {
            try {
                model.markTeamMessagesAsRead(Integer.parseInt(targetId));
            } catch (NumberFormatException ignored) {
            }
        } else {
            model.markMessagesAsRead(isGroupChat, targetId);
        }
    }

    private void onEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(AppTheme.BG);

        root.add(createHeader(), BorderLayout.NORTH);

        JPanel centerArea = new JPanel(new BorderLayout());
        centerArea.setBackground(AppTheme.BG);

        messageListPanel = new MessageListPanel();
        JScrollPane scrollPane = new JScrollPane(messageListPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getViewport().setBackground(AppTheme.BG);
        messageListPanel.attachScrollPane(scrollPane);

        centerArea.add(scrollPane, BorderLayout.CENTER);
        centerArea.add(createInputArea(), BorderLayout.SOUTH);

        root.add(centerArea, BorderLayout.CENTER);

        if (isGroupChat) {
            memberSidebar = createMemberSidebar();
            root.add(memberSidebar, BorderLayout.EAST);
        }

        setContentPane(root);
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setBackground(AppTheme.CARD);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER),
            BorderFactory.createEmptyBorder(10, 16, 10, 16)
        ));

        headerAvatar = new Avatar(targetName, 40, isGroupChat);
        if (!isGroupChat) {
            headerAvatar.setOnline(isUserOnline(targetId));
        }

        JPanel titleCol = new JPanel(new BorderLayout(0, 2));
        titleCol.setOpaque(false);

        String titleText = isTeamChat ? targetName + " (小组)" : targetName;
        JLabel titleLabel = new JLabel(titleText);
        titleLabel.setFont(AppTheme.uiFont(Font.BOLD, 15f));
        titleLabel.setForeground(AppTheme.TEXT);

        headerSubtitleLabel = new JLabel();
        headerSubtitleLabel.setFont(AppTheme.uiFont(Font.PLAIN, 12f));

        titleCol.add(titleLabel, BorderLayout.NORTH);
        titleCol.add(headerSubtitleLabel, BorderLayout.SOUTH);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        rightBtns.setOpaque(false);

        if (isGroupChat) {
            toggleMembersButton = new JButton("成员");
            AppTheme.ghost(toggleMembersButton);
            toggleMembersButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            toggleMembersButton.addActionListener(e -> {
                if (memberSidebar != null) {
                    memberSidebar.setVisible(!memberSidebar.isVisible());
                    revalidate();
                }
            });
            rightBtns.add(toggleMembersButton);
        }

        JButton transferBtn = new JButton("传输");
        AppTheme.ghost(transferBtn);
        transferBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        transferBtn.addActionListener(e -> TransferCenter.showCenter());
        rightBtns.add(transferBtn);

        JPanel leftGroup = new JPanel(new BorderLayout(10, 0));
        leftGroup.setOpaque(false);
        leftGroup.add(headerAvatar, BorderLayout.WEST);
        leftGroup.add(titleCol, BorderLayout.CENTER);

        header.add(leftGroup, BorderLayout.CENTER);
        header.add(rightBtns, BorderLayout.EAST);
        return header;
    }

    private JPanel createMemberSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(220, 0));
        sidebar.setBackground(AppTheme.CARD);
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, AppTheme.BORDER));

        memberHeaderLabel = new JLabel(isTeamChat ? "小组成员 (0)" : "群成员 (0)");
        memberHeaderLabel.setFont(AppTheme.uiFont(Font.BOLD, 13f));
        memberHeaderLabel.setForeground(AppTheme.TEXT);
        memberHeaderLabel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER),
            BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        memberListModel = new DefaultListModel<>();
        memberList = new JList<>(memberListModel);
        memberList.setBackground(AppTheme.CARD);
        memberList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        memberList.setFixedCellHeight(42);
        memberList.setCellRenderer(new MemberCellRenderer());
        memberList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    String member = memberList.getSelectedValue();
                    if (member != null && !member.equals(controller.getCurrentUsername())) {
                        controller.openPrivateChat(member);
                    }
                }
            }
        });

        JScrollPane scroll = new JScrollPane(memberList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JLabel tipLabel = new JLabel("双击成员发起私聊");
        tipLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11f));
        tipLabel.setForeground(AppTheme.TEXT_MUTED);
        tipLabel.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));

        sidebar.add(memberHeaderLabel, BorderLayout.NORTH);
        sidebar.add(scroll, BorderLayout.CENTER);
        sidebar.add(tipLabel, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel createInputArea() {
        JPanel wrapper = new JPanel(new BorderLayout(0, 6));
        wrapper.setBackground(AppTheme.CARD);
        wrapper.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, AppTheme.BORDER),
            BorderFactory.createEmptyBorder(8, 14, 10, 14)
        ));

        // 顶部工具栏
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        toolbar.setOpaque(false);

        if (isTeamChat) {
            JLabel teamHint = new JLabel("小组仅支持文字消息，文件/图片请在所属群聊发送");
            teamHint.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
            teamHint.setForeground(AppTheme.TEXT_MUTED);
            toolbar.add(teamHint);
        } else {
            sendImageButton = new JButton("图片");
            AppTheme.ghost(sendImageButton);
            sendImageButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            sendImageButton.addActionListener(e -> sendImage());

            sendFileButton = new JButton("文件");
            AppTheme.ghost(sendFileButton);
            sendFileButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            sendFileButton.addActionListener(e -> sendFile());

            toolbar.add(sendImageButton);
            toolbar.add(sendFileButton);

            if (voiceCallController != null) {
                voiceCallButton = new JButton("语音");
                AppTheme.ghost(voiceCallButton);
                voiceCallButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                voiceCallButton.addActionListener(e -> initiateVoiceCall());
                toolbar.add(voiceCallButton);
            }
        }

        // 多行输入框
        messageInput = new JTextArea(3, 20);
        messageInput.setFont(AppTheme.uiFont(Font.PLAIN, 13.5f));
        messageInput.setForeground(AppTheme.TEXT);
        messageInput.setLineWrap(true);
        messageInput.setWrapStyleWord(true);
        AppTheme.placeholder(messageInput, "输入消息...");

        messageInput.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "send-msg");
        messageInput.getActionMap().put("send-msg", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendMessage();
            }
        });
        messageInput.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), DefaultEditorKit.insertBreakAction);
        messageInput.getInputMap().put(KeyStroke.getKeyStroke("ctrl ENTER"), DefaultEditorKit.insertBreakAction);

        JScrollPane inputScroll = new JScrollPane(messageInput);
        inputScroll.setBorder(BorderFactory.createEmptyBorder());
        inputScroll.setPreferredSize(new Dimension(0, 76));
        inputScroll.setMinimumSize(new Dimension(0, 72));
        inputScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140));
        inputScroll.getVerticalScrollBar().setUnitIncrement(12);

        RoundedPanel inputBox = new RoundedPanel(10, AppTheme.BG, new BorderLayout());
        inputBox.setBorderColor(AppTheme.BORDER);
        inputBox.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        inputBox.add(inputScroll, BorderLayout.CENTER);

        // 底部栏
        JPanel bottomBar = new JPanel(new BorderLayout(8, 0));
        bottomBar.setOpaque(false);

        JPanel leftStatus = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        leftStatus.setOpaque(false);

        JLabel shortcutHint = new JLabel("Enter 发送 · Shift+Enter 换行");
        shortcutHint.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        shortcutHint.setForeground(AppTheme.TEXT_MUTED);

        statusLabel = new JLabel("就绪");
        statusLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        statusLabel.setForeground(AppTheme.TEXT_MUTED);

        leftStatus.add(shortcutHint);
        leftStatus.add(statusLabel);

        sendButton = new JButton("发送");
        AppTheme.primary(sendButton);
        sendButton.setPreferredSize(new Dimension(88, 32));
        sendButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sendButton.addActionListener(e -> sendMessage());

        bottomBar.add(leftStatus, BorderLayout.WEST);
        bottomBar.add(sendButton, BorderLayout.EAST);

        wrapper.add(toolbar, BorderLayout.NORTH);
        wrapper.add(inputBox, BorderLayout.CENTER);
        wrapper.add(bottomBar, BorderLayout.SOUTH);
        return wrapper;
    }

    private boolean isUserOnline(String username) {
        ArrayList<String> online = model.getOnlineUsers();
        return online != null && online.contains(username);
    }

    private List<String> resolveCurrentMembers() {
        if (!isGroupChat) {
            return new ArrayList<>();
        }
        try {
            int id = Integer.parseInt(targetId);
            if (isTeamChat) {
                Org_info org = model.getOrgs().get(id);
                if (org != null && org.getMembers() != null) {
                    return new ArrayList<>(org.getMembers());
                }
                return new ArrayList<>();
            }
            List<String> members = controller.getGroupMembers(targetId);
            return members == null ? new ArrayList<>() : new ArrayList<>(members);
        } catch (NumberFormatException e) {
            return new ArrayList<>();
        }
    }

    private void refreshPresenceAndMembers() {
        onEdt(() -> {
            if (!isGroupChat) {
                boolean online = isUserOnline(targetId);
                headerAvatar.setOnline(online);
                headerSubtitleLabel.setText(online ? "\u25cf 在线" : "\u25cb 已离线");
                headerSubtitleLabel.setForeground(online ? AppTheme.SUCCESS : AppTheme.TEXT_MUTED);
                return;
            }

            List<String> members = resolveCurrentMembers();
            int onlineCount = 0;
            for (String m : members) {
                if (isUserOnline(m)) {
                    onlineCount++;
                }
            }
            if (isTeamChat) {
                headerSubtitleLabel.setText("小组 · " + members.size() + " 名成员 · 仅文字消息");
                headerSubtitleLabel.setForeground(AppTheme.TEXT_MUTED);
            } else {
                headerSubtitleLabel.setText(members.size() + " 名成员 · " + onlineCount + " 人在线");
                headerSubtitleLabel.setForeground(onlineCount > 0 ? AppTheme.TEXT_BODY : AppTheme.TEXT_MUTED);
            }

            if (memberListModel != null) {
                String selected = memberList.getSelectedValue();
                memberListModel.clear();
                members.sort((a, b) -> {
                    boolean oa = isUserOnline(a);
                    boolean ob = isUserOnline(b);
                    if (oa != ob) {
                        return oa ? -1 : 1;
                    }
                    return a.compareToIgnoreCase(b);
                });
                for (String m : members) {
                    memberListModel.addElement(m);
                }
                if (memberHeaderLabel != null) {
                    memberHeaderLabel.setText((isTeamChat ? "小组成员 (" : "群成员 (") + members.size() + ")");
                }
                if (selected != null) {
                    int idx = memberListModel.indexOf(selected);
                    if (idx >= 0) {
                        memberList.setSelectedIndex(idx);
                    }
                }
            }
        });
    }

    private void sendMessage() {
        String raw = messageInput.getText();
        String message = raw == null ? "" : raw.trim();
        if (message.isEmpty()) {
            updateStatus("消息不能为空");
            statusLabel.setForeground(AppTheme.DANGER);
            return;
        }
        statusLabel.setForeground(AppTheme.TEXT_MUTED);
        updateStatus("发送中...");

        if (isGroupChat && !isTeamChat) {
            controller.sendGroupMessage(targetId, message);
        } else if (isTeamChat) {
            controller.sendTeamMessage(targetId, message);
        } else {
            controller.sendPrivateMessage(targetId, message);
        }

        clearMessageInput();
    }

    private void sendFile() {
        if (isTeamChat) {
            showError("请在所属群聊中发送文件");
            return;
        }
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("选择要发送的文件");
        int result = fileChooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File selectedFile = fileChooser.getSelectedFile();
        String currentUser = controller.getCurrentUsername();
        boolean success;
        if (isGroupChat) {
            try {
                int groupId = Integer.parseInt(targetId);
                success = controller.sendGroupFile(currentUser, groupId, selectedFile, null);
            } catch (NumberFormatException e) {
                showError("群组ID格式错误");
                return;
            }
        } else {
            success = controller.sendPrivateFile(currentUser, targetId, selectedFile, null);
        }

        if (success) {
            updateStatus("正在发送文件：" + selectedFile.getName());
            Toast.show(this, "开始发送：" + selectedFile.getName(), Toast.Kind.INFO);
            TransferCenter.showCenter();
        }
    }

    private void sendImage() {
        if (isTeamChat) {
            showError("请在所属群聊中发送图片");
            return;
        }
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("选择要发送的图片");
        fileChooser.setFileFilter(new FileNameExtensionFilter("图片文件", "jpg", "jpeg", "png", "gif", "bmp"));
        int result = fileChooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File selectedFile = fileChooser.getSelectedFile();
        if (controller.sendImageFile(isGroupChat, targetId, selectedFile)) {
            updateStatus("正在发送图片：" + selectedFile.getName());
            Toast.show(this, "开始发送图片：" + selectedFile.getName(), Toast.Kind.INFO);
            TransferCenter.showCenter();
        }
    }

    private void initiateVoiceCall() {
        if (voiceCallController == null) {
            showError("实验模式未启用原项目的 P2P 语音功能");
            return;
        }
        try {
            if (isGroupChat) {
                List<String> participants = controller.getGroupMembers(targetId);
                if (participants == null || participants.isEmpty()) {
                    showError("无法获取群组成员信息");
                    return;
                }
                String currentUser = controller.getCurrentUsername();
                participants.removeIf(username -> username.equals(currentUser));
                if (participants.isEmpty()) {
                    showError("群组中没有其他成员");
                    return;
                }
                voiceCallController.initiateConference(participants);
                displayMessage("系统消息: 已发起群组语音会议");
            } else {
                voiceCallController.initiateCall(targetId);
                displayMessage("系统消息: 正在呼叫 " + targetName);
            }
        } catch (Exception e) {
            showError("发起语音通话失败: " + e.getMessage());
        }
    }

    private void loadChatHistory() {
        Chat_info chatInfo = new Chat_info();
        chatInfo.setType(isGroupChat);
        if (isGroupChat) {
            try {
                chatInfo.setGroup_id(Integer.parseInt(targetId));
            } catch (NumberFormatException e) {
                showError("群组ID格式错误");
                return;
            }
        } else {
            chatInfo.setFrom_username(controller.getCurrentUsername());
            chatInfo.setTo_username(targetId);
        }

        loadingHistory = true;
        messageListPanel.clearAll();
        messageListPanel.addSystemNotice("正在加载消息...");

        List<Chat_info> unreadMessages;
        if (isTeamChat) {
            unreadMessages = model.getTeamUnreadMessages(Integer.parseInt(targetId));
        } else {
            unreadMessages = model.getUnreadMessages(isGroupChat, targetId);
        }

        controller.loadChatHistory(chatInfo, history -> onEdt(() -> {
            messageListPanel.clearAll();
            List<HistoryRecord> records = parseHistoryRecords(history);
            String currentUser = controller.getCurrentUsername();

            int unreadCount = unreadMessages == null ? 0 : unreadMessages.size();
            int splitIndex = unreadCount > 0 && unreadCount <= records.size()
                ? records.size() - unreadCount
                : -1;

            for (int i = 0; i < records.size(); i++) {
                if (i == splitIndex) {
                    messageListPanel.addSystemNotice("以下为新消息");
                }
                HistoryRecord rec = records.get(i);
                boolean isSelf = rec.sender != null && rec.sender.equals(currentUser);
                messageListPanel.addChatBubble(rec.sender, rec.text, formatDisplayTime(rec.timestamp),
                    isSelf, isGroupChat, ChatView.this);
            }

            if (unreadCount > records.size()) {
                messageListPanel.addSystemNotice("以下为新消息");
                String nowTime = LocalDateTime.now().format(SHORT_TIME_FORMATTER);
                for (Chat_info msg : unreadMessages) {
                    boolean isSelf = msg.getFrom_username() != null && msg.getFrom_username().equals(currentUser);
                    messageListPanel.addChatBubble(msg.getFrom_username(), msg.getText(), nowTime,
                        isSelf, isGroupChat, ChatView.this);
                }
            }

            if (unreadCount > 0) {
                markCurrentChatRead();
            }

            loadingHistory = false;
            if (!pendingLive.isEmpty()) {
                for (Chat_info live : pendingLive) {
                    appendLiveMessage(live);
                }
                pendingLive.clear();
            }
            updateStatus("就绪");
            messageListPanel.scrollToBottom();
        }));
    }

    private List<HistoryRecord> parseHistoryRecords(List<String> lines) {
        List<HistoryRecord> records = new ArrayList<>();
        if (lines == null) {
            return records;
        }
        HistoryRecord current = null;
        for (String line : lines) {
            Matcher m = HISTORY_LINE_PATTERN.matcher(line);
            if (m.matches()) {
                current = new HistoryRecord(m.group(1), m.group(2), new StringBuilder(m.group(3)));
                records.add(current);
            } else if (current != null) {
                current.textBuilder.append('\n').append(line);
            } else if (!line.isEmpty()) {
                records.add(new HistoryRecord("", "", new StringBuilder(line)));
            }
        }
        for (HistoryRecord rec : records) {
            rec.text = rec.textBuilder.toString();
        }
        return records;
    }

    private String formatDisplayTime(String fullTimestamp) {
        if (fullTimestamp == null || fullTimestamp.isEmpty()) {
            return "";
        }
        if (fullTimestamp.length() >= 19) {
            return fullTimestamp.substring(11, 19);
        }
        return fullTimestamp;
    }

    public void displayMessage(String message) {
        onEdt(() -> {
            if (message != null && !message.isEmpty()) {
                messageListPanel.addSystemNotice(message);
            }
        });
    }

    public void addMessage(String message) {
        onEdt(() -> {
            if (message == null || message.isEmpty()) {
                return;
            }
            String nowTime = LocalDateTime.now().format(SHORT_TIME_FORMATTER);
            messageListPanel.addChatBubble(targetName, message, nowTime, false, isGroupChat, this);
        });
    }

    public void showSystemNotice(String notice) {
        onEdt(() -> {
            messageListPanel.addSystemNotice(notice);
            updateStatus(notice);
        });
    }

    public void clearMessageInput() {
        onEdt(() -> {
            messageInput.setText("");
            messageInput.requestFocusInWindow();
        });
    }

    public void showError(String error) {
        onEdt(() -> JOptionPane.showMessageDialog(this, error, "错误", JOptionPane.ERROR_MESSAGE));
    }

    public void showMessage(String message) {
        onEdt(() -> JOptionPane.showMessageDialog(this, message, "提示", JOptionPane.INFORMATION_MESSAGE));
    }

    public void updateStatus(String status) {
        onEdt(() -> statusLabel.setText(status));
    }

    @Override
    public void onModelUpdate(UpdateType updateType) {
        onEdt(() -> {
            if (updateType == UpdateType.USERS || updateType == UpdateType.GROUPS
                || updateType == UpdateType.ORGANIZATIONS) {
                refreshPresenceAndMembers();
                return;
            }
            if (updateType != UpdateType.CHAT) {
                return;
            }
            Chat_info lastChat = model.getLastChatMessage();
            if (lastChat == null || !isRelevant(lastChat)) {
                return;
            }
            if (loadingHistory) {
                pendingLive.add(lastChat);
            } else {
                appendLiveMessage(lastChat);
            }
        });
    }

    private boolean isRelevant(Chat_info chat) {
        if (isGroupChat && chat.isType()) {
            if (chat.isOrg() != isTeamChat) {
                return false;
            }
            try {
                return chat.getGroup_id() == Integer.parseInt(targetId);
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if (!isGroupChat && !chat.isType()) {
            String from = chat.getFrom_username();
            String to = chat.getTo_username();
            String currentUser = controller.getCurrentUsername();
            if (from == null || to == null || currentUser == null) {
                return false;
            }
            return (from.equals(currentUser) && to.equals(targetId))
                || (from.equals(targetId) && to.equals(currentUser));
        }
        return false;
    }

    private void appendLiveMessage(Chat_info chat) {
        String currentUser = controller.getCurrentUsername();
        String from = chat.getFrom_username();
        boolean isSelf = from != null && from.equals(currentUser);
        String nowTime = LocalDateTime.now().format(SHORT_TIME_FORMATTER);

        messageListPanel.addChatBubble(from, chat.getText(), nowTime, isSelf, isGroupChat, this);
        updateStatus("就绪");

        if (!isSelf) {
            if (isActive()) {
                markCurrentChatRead();
            } else {
                setTitle("[新消息] " + baseTitle);
            }
        }
    }

    public void updateUserList() {
        refreshPresenceAndMembers();
    }

    public void updateGroupList() {
        refreshPresenceAndMembers();
    }

    public boolean isGroupChat() {
        return isGroupChat;
    }

    public String getTargetId() {
        return targetId;
    }

    @Override
    public void dispose() {
        model.removeObserver(this);
        controller.removeChatView(this);
        super.dispose();
    }

    private final class MemberCellRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            String member = (String) value;
            boolean online = isUserOnline(member);
            boolean isSelf = member.equals(controller.getCurrentUsername());

            JPanel panel = new JPanel(new BorderLayout(8, 0));
            panel.setBackground(isSelected ? AppTheme.ACCENT_SOFT : AppTheme.CARD);
            panel.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 10));

            Avatar avatar = new Avatar(member, 28);
            avatar.setOnline(online);

            JLabel name = new JLabel(isSelf ? member + " (我)" : member);
            name.setFont(AppTheme.uiFont(isSelf ? Font.BOLD : Font.PLAIN, 12.5f));
            name.setForeground(isSelf ? AppTheme.ACCENT : (online ? AppTheme.TEXT : AppTheme.TEXT_MUTED));

            panel.add(avatar, BorderLayout.WEST);
            panel.add(name, BorderLayout.CENTER);
            return panel;
        }
    }

    private static final class HistoryRecord {
        final String timestamp;
        final String sender;
        final StringBuilder textBuilder;
        String text;

        HistoryRecord(String timestamp, String sender, StringBuilder textBuilder) {
            this.timestamp = timestamp;
            this.sender = sender;
            this.textBuilder = textBuilder;
        }
    }
}
