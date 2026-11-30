package client.view;

import client.controller.ChatController;
import client.controller.VoiceCallController;
import client.handler.FileMessageHandler;
import client.model.ClientModel;
import client.model.ClientModel.ModelObserver;
import client.model.ClientModel.UpdateType;
import info.Chat_info;
import info.Group_info;
import info.Org_info;
import io.FileIO;

import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.text.DefaultCaret;
import javax.swing.text.DefaultEditorKit;

import static client.view.UiTheme.*;

public class ChatView extends JPanel implements ModelObserver {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Pattern SAVED_HEADER =
            Pattern.compile("^((?:\\d{4}-\\d{2}-\\d{2}[ T])?\\d{2}:\\d{2}:\\d{2})\\|([^|]+)\\|(.*)$");
    private static final Pattern SAVED_FILE =
            Pattern.compile("(?m)^\\[点击此处下载文件: ([0-9a-f-]+)\\]\\r?$");
    private static final Pattern SAVED_IMAGE =
            Pattern.compile("(?m)^\\[图片ID:([0-9a-f-]+)\\]\\r?$");
    private static final Color OWN_BUBBLE = new Color(0x0077CC);
    private static final int BUBBLE_TEXT_WIDTH = 320;

    private final ChatController controller;
    private final ClientModel model;
    private final boolean groupChat;
    private final boolean teamChat;
    private final String targetId;
    private final String targetName;
    private final VoiceCallController voiceCallController;
    private final MessageList messageList = new MessageList();
    private final JScrollPane messageScroll = new JScrollPane(messageList);
    private final JTextArea messageInput = new JTextArea(3, 30);
    private final JLabel statusLabel = label("Enter 发送 · Shift+Enter 换行", 12, Font.PLAIN, MUTED);
    private final JLabel conversationStatus = label("", 13, Font.PLAIN, MUTED);
    private final JLabel empty = label("正在加载会话…", 15, Font.PLAIN, MUTED);
    private final CardLayout transcriptLayout = new CardLayout();
    private final JPanel transcript = panel(transcriptLayout, BACKGROUND);
    private final List<Entry> pending = new ArrayList<>();
    private boolean loading = true;
    private boolean active;
    private boolean closed;
    private JDialog imagePreview;

    public ChatView(ChatController controller, ClientModel model, boolean isGroupChat,
                    String targetId, String targetName, boolean isTeamChat) {
        super(new BorderLayout());
        this.controller = controller;
        this.model = model;
        this.groupChat = isGroupChat;
        this.teamChat = isTeamChat;
        this.targetId = targetId;
        this.targetName = targetName;
        voiceCallController = controller.getVoiceCallController();

        setBackground(BACKGROUND);
        add(createHeader(), BorderLayout.NORTH);
        add(createTranscript(), BorderLayout.CENTER);
        add(createComposer(), BorderLayout.SOUTH);
        model.addObserver(this);
        controller.setChatView(this);
        refreshConversationStatus();
        loadChatHistory();
    }

    private JPanel createHeader() {
        JPanel header = panel(new BorderLayout(12, 0), SURFACE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
                BorderFactory.createEmptyBorder(14, 20, 14, 20)));
        header.add(avatar(targetName, 40), BorderLayout.WEST);
        JPanel heading = panel(new BorderLayout(0, 2), SURFACE);
        JLabel title = label(targetName, 19, Font.BOLD, TEXT);
        title.setToolTipText("会话：" + targetName);
        heading.add(title, BorderLayout.CENTER);
        heading.add(conversationStatus, BorderLayout.SOUTH);
        header.add(heading, BorderLayout.CENTER);
        if (groupChat) {
            JPanel tools = panel(new FlowLayout(FlowLayout.RIGHT, 0, 1), SURFACE);
            JButton members = button("查看成员", false);
            members.addActionListener(e -> showMembers());
            tools.add(members);
            header.add(tools, BorderLayout.EAST);
        }
        return header;
    }

    private JPanel createTranscript() {
        styleScroll(messageScroll);
        messageScroll.setBorder(null);
        messageScroll.getViewport().setBackground(BACKGROUND);
        messageScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        empty.setHorizontalAlignment(SwingConstants.CENTER);
        transcript.add(empty, "empty");
        transcript.add(messageScroll, "messages");
        return transcript;
    }

    private JPanel createComposer() {
        JPanel composer = panel(new BorderLayout(0, 9), SURFACE);
        composer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER),
                BorderFactory.createEmptyBorder(10, 20, 12, 20)));
        messageInput.setLineWrap(true);
        messageInput.setWrapStyleWord(true);
        styleInput(messageInput);
        messageInput.setBackground(SURFACE);
        messageInput.setBorder(BorderFactory.createEmptyBorder(5, 1, 5, 1));
        messageInput.getAccessibleContext().setAccessibleName("输入消息");
        messageInput.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send");
        messageInput.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK),
                DefaultEditorKit.insertBreakAction);
        messageInput.getActionMap().put("send", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { sendMessage(); }
        });
        JScrollPane inputScroll = new JScrollPane(messageInput);
        styleScroll(inputScroll);
        inputScroll.setBorder(null);
        inputScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        composer.add(inputScroll, BorderLayout.CENTER);

        JPanel footer = panel(new BorderLayout(6, 0), SURFACE);
        JPanel attachments = panel(new FlowLayout(FlowLayout.LEFT, 6, 0), SURFACE);
        if (!teamChat) {
            JButton image = button("发送图片", false);
            image.addActionListener(e -> sendImage());
            attachments.add(image);
            JButton file = button("发送文件", false);
            file.addActionListener(e -> sendFile());
            attachments.add(file);
            if (voiceCallController != null) {
                JButton call = button("语音通话", false);
                call.addActionListener(e -> initiateVoiceCall());
                attachments.add(call);
            }
        }
        footer.add(attachments, BorderLayout.WEST);
        statusLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        footer.add(statusLabel, BorderLayout.CENTER);
        JButton send = button("发送", true);
        send.addActionListener(e -> sendMessage());
        footer.add(send, BorderLayout.EAST);
        composer.add(footer, BorderLayout.SOUTH);
        return composer;
    }

    private List<String> members() {
        int id = Integer.parseInt(targetId);
        if (teamChat) {
            Org_info team = model.getOrgs().get(id);
            return team == null ? List.of() : List.copyOf(team.getMembers());
        }
        Group_info group = model.getGroups().get(id);
        return group == null ? List.of() : List.copyOf(group.getMembers());
    }

    private void showMembers() {
        List<String> online = model.getOnlineUsers();
        List<String> names = members().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        JList<String> list = new JList<>(names.stream()
                .map(name -> name + (online.contains(name) ? "　在线" : "　离线")).toArray(String[]::new));
        list.setFont(font(14, Font.PLAIN));
        list.setBackground(SURFACE);
        list.setForeground(TEXT);
        list.setFixedCellHeight(29);
        JScrollPane scroll = new JScrollPane(list);
        styleScroll(scroll);
        scroll.setPreferredSize(new Dimension(260, Math.min(280, Math.max(85, names.size() * 29 + 5))));
        JOptionPane.showMessageDialog(this, scroll, "会话成员", JOptionPane.PLAIN_MESSAGE);
    }

    private void refreshConversationStatus() {
        if (groupChat) {
            conversationStatus.setText((teamChat ? "小组" : "群聊") + " · " + members().size() + " 位成员");
            conversationStatus.setForeground(MUTED);
        } else {
            boolean online = model.getOnlineUsers().contains(targetId);
            conversationStatus.setText(online ? "私聊 · 对方在线" : "私聊 · 对方离线");
            conversationStatus.setForeground(online ? SUCCESS : MUTED);
        }
    }

    private void sendMessage() {
        String message = messageInput.getText();
        if (message.isBlank()) {
            messageInput.requestFocusInWindow();
            return;
        }
        boolean written;
        if (teamChat) written = controller.sendTeamMessage(targetId, message);
        else if (groupChat) written = controller.sendGroupMessage(targetId, message);
        else written = controller.sendPrivateMessage(targetId, message);
        if (written) {
            clearMessageInput();
            updateStatus("Enter 发送 · Shift+Enter 换行");
        }
    }

    private void sendFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择要发送的文件");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File selected = chooser.getSelectedFile();
        String description = JOptionPane.showInputDialog(this, "文件说明（可选）", "发送文件",
                JOptionPane.PLAIN_MESSAGE);
        if (description == null) return;
        String currentUser = controller.getCurrentUsername();
        boolean queued = groupChat
                ? controller.sendGroupFile(currentUser, Integer.parseInt(targetId), selected, description)
                : controller.sendPrivateFile(currentUser, targetId, selected, description);
        if (queued) updateStatus("已加入传输队列");
    }

    private void sendImage() {
        if (groupChat) controller.sendGroupImage(targetId);
        else controller.sendPrivateImage(targetId);
    }

    private void initiateVoiceCall() {
        if (groupChat) {
            List<String> participants = members().stream()
                    .filter(user -> !user.equals(controller.getCurrentUsername())).toList();
            if (participants.isEmpty()) {
                showError("群聊中没有其他成员");
                return;
            }
            voiceCallController.initiateConference(new ArrayList<>(participants));
            showMessage("已发起群组语音会议");
        } else {
            voiceCallController.initiateCall(targetId);
            showMessage("正在呼叫 " + targetName);
        }
    }

    private void loadChatHistory() {
        Chat_info query = new Chat_info();
        query.setType(groupChat);
        query.setIsOrg(teamChat);
        if (groupChat) query.setGroup_id(Integer.parseInt(targetId));
        else {
            query.setFrom_username(controller.getCurrentUsername());
            query.setTo_username(targetId);
        }
        List<Chat_info> unread = model.getUnreadMessages(groupChat, teamChat, targetId);
        controller.loadChatHistory(query, history -> {
            List<Entry> entries = parseHistory(history);
            SwingUtilities.invokeLater(() -> {
                if (closed) return;
                Set<MessageKey> saved = new HashSet<>();
                for (Entry entry : entries) {
                    appendEntry(entry);
                    saved.add(new MessageKey(entry.sender(), entry.text()));
                }
                for (Chat_info message : unread) {
                    Entry entry = entryOf(message);
                    if (!saved.contains(new MessageKey(entry.sender(), entry.text()))) appendEntry(entry);
                }
                pending.forEach(this::appendEntry);
                pending.clear();
                loading = false;
                empty.setText("这段会话还没有消息");
                messageList.revalidate();
                messageList.repaint();
                scrollToBottom();
            });
        });
    }

    private static List<Entry> parseHistory(List<String> lines) {
        List<Entry> history = new ArrayList<>();
        String time = "";
        String sender = "";
        StringBuilder body = null;
        for (String line : lines) {
            Matcher header = SAVED_HEADER.matcher(line);
            if (header.matches()) {
                if (body != null) history.add(savedEntry(time, sender, body.toString()));
                time = header.group(1);
                sender = header.group(2);
                body = new StringBuilder(header.group(3));
            } else if (body == null) {
                history.add(new Entry("", "", line));
            } else {
                body.append('\n').append(line);
            }
        }
        if (body != null) history.add(savedEntry(time, sender, body.toString()));
        return history;
    }

    private static Entry savedEntry(String time, String sender, String body) {
        return time.contains("T")
                ? new Entry(time.replace('T', ' '), sender, FileIO.decodeChatRecordText(body))
                : new Entry(time, sender, body);
    }

    private static Entry entryOf(Chat_info message) {
        return new Entry(LocalDateTime.now().format(CLOCK), message.getFrom_username(), message.getText());
    }

    private void appendEntry(Entry entry) {
        boolean own = Objects.equals(entry.sender(), controller.getCurrentUsername());
        JPanel row = panel(new BorderLayout(), BACKGROUND);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 13, 0));
        if (entry.sender().isEmpty()) {
            JLabel notice = label(entry.text(), 12, Font.PLAIN, MUTED);
            notice.setHorizontalAlignment(SwingConstants.CENTER);
            row.add(notice, BorderLayout.CENTER);
        } else {
            JPanel cluster = panel(new BorderLayout(9, 0), BACKGROUND);
            JPanel profile = panel(new BorderLayout(), BACKGROUND);
            profile.add(avatar(entry.sender(), 32), BorderLayout.NORTH);
            cluster.add(profile, own ? BorderLayout.EAST : BorderLayout.WEST);

            String time = displayTime(entry.time());
            String detail = groupChat && !own ? entry.sender() + "   " + time : time;
            JLabel meta = label(detail, 12, Font.PLAIN, MUTED);
            meta.setHorizontalAlignment(own ? SwingConstants.RIGHT : SwingConstants.LEFT);
            JPanel message = panel(new BorderLayout(0, 4), BACKGROUND);
            message.add(meta, BorderLayout.NORTH);
            message.add(createBubble(entry.text(), own), BorderLayout.CENTER);
            cluster.add(message, BorderLayout.CENTER);
            row.add(cluster, own ? BorderLayout.EAST : BorderLayout.WEST);
        }
        boolean firstMessage = !messageList.hasMessages();
        messageList.append(row);
        if (firstMessage) transcriptLayout.show(transcript, "messages");
    }

    private static String displayTime(String time) {
        if (time.length() >= 16) {
            return time.startsWith(LocalDate.now() + " ") ? time.substring(11, 16) : time.substring(0, 16);
        }
        return time.length() >= 5 ? time.substring(0, 5) : time;
    }

    private JPanel createBubble(String body, boolean own) {
        Color fill = own ? OWN_BUBBLE : SURFACE;
        JPanel bubble = new JPanel(new BorderLayout(0, 8)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 17, 17);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        bubble.setOpaque(false);
        bubble.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        addBubbleContent(bubble, body == null ? "" : body, own);
        return bubble;
    }

    private void addBubbleContent(JPanel bubble, String body, boolean own) {
        Color foreground = own ? ON_ACCENT : TEXT;
        Matcher file = SAVED_FILE.matcher(body);
        if (!file.find() || !(body.startsWith("[文件] ") || body.startsWith("[图片] "))) {
            bubble.add(messageText(body, foreground), BorderLayout.CENTER);
            return;
        }
        String id = file.group(1);
        String caption = SAVED_IMAGE.matcher(body.substring("[文件] ".length(), file.start()))
                .replaceAll("").stripTrailing();
        bubble.add(messageText(caption, foreground), BorderLayout.NORTH);
        if (FileMessageHandler.getFileInfo(id) == null) {
            bubble.add(label("附件已失效", 12, Font.PLAIN, own ? ON_ACCENT : MUTED), BorderLayout.SOUTH);
            return;
        }

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        controls.setOpaque(false);
        ImageIcon thumbnail = FileMessageHandler.getImage(id);
        if (thumbnail != null) {
            JLabel image = new JLabel(thumbnail, SwingConstants.LEFT);
            bubble.add(image, BorderLayout.CENTER);
            JButton preview = button("预览图片", false);
            preview.addActionListener(e -> showImagePreview(id));
            controls.add(preview);
        }
        JButton save = button("另存为…", false);
        save.addActionListener(e -> FileMessageHandler.downloadFile(this, id));
        controls.add(save);
        bubble.add(controls, BorderLayout.SOUTH);
    }

    private static JTextArea messageText(String text, Color foreground) {
        JTextArea area = new JTextArea();
        ((DefaultCaret) area.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        area.setText(text);
        area.setFont(font(14, Font.PLAIN));
        area.setForeground(foreground);
        area.setSelectionColor(BORDER);
        area.setSelectedTextColor(TEXT);
        area.setOpaque(false);
        area.setEditable(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        int width = Math.max(14, Math.min(BUBBLE_TEXT_WIDTH, area.getPreferredSize().width + 1));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setSize(width, Integer.MAX_VALUE);
        area.setPreferredSize(new Dimension(width, area.getPreferredSize().height));
        return area;
    }

    private void showImagePreview(String id) {
        ImageIcon preview = FileMessageHandler.getImage(id);
        if (preview == null) {
            showError("图片预览不可用");
            return;
        }
        if (imagePreview != null) imagePreview.dispose();
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "图片预览", Dialog.ModalityType.MODELESS);
        imagePreview = dialog;
        JPanel content = panel(new BorderLayout(0, 9), SURFACE);
        content.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        content.add(new JLabel(preview, SwingConstants.CENTER), BorderLayout.CENTER);
        JButton save = button("保存原图…", true);
        save.addActionListener(e -> FileMessageHandler.downloadFile(dialog, id));
        content.add(save, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(230, 130));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private boolean isAtBottom() {
        JScrollBar bar = messageScroll.getVerticalScrollBar();
        return bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 20;
    }

    private void scrollToBottom() {
        SwingUtilities.invokeLater(() -> {
            if (closed) return;
            JScrollBar bar = messageScroll.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    private static final class MessageList extends JPanel implements Scrollable {
        private final JPanel rows = new JPanel();

        MessageList() {
            super(new BorderLayout());
            setBackground(BACKGROUND);
            setBorder(BorderFactory.createEmptyBorder(19, 20, 7, 16));
            rows.setOpaque(false);
            rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
            add(rows, BorderLayout.NORTH);
        }

        boolean hasMessages() { return rows.getComponentCount() > 0; }
        void append(JPanel row) { rows.add(row); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
        @Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 20;
        }
        @Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(20, visibleRect.height - 20);
        }
    }

    private boolean isRelevant(Chat_info message) {
        if (groupChat) {
            return message.isType() && message.isOrg() == teamChat
                    && targetId.equals(String.valueOf(message.getGroup_id()));
        }
        String current = controller.getCurrentUsername();
        return !message.isType()
                && ((Objects.equals(message.getFrom_username(), current) && targetId.equals(message.getTo_username()))
                || (targetId.equals(message.getFrom_username()) && Objects.equals(message.getTo_username(), current)));
    }

    @Override public void onModelUpdate(UpdateType updateType) {
        if (updateType == UpdateType.CHAT) {
            Chat_info message = model.getLastChatMessage();
            if (message != null && isRelevant(message)) {
                onEdt(() -> {
                    if (closed) return;
                    addEntry(entryOf(message));
                    if (active) model.markMessagesAsRead(groupChat, teamChat, targetId);
                });
            }
        } else if (updateType == UpdateType.USERS || updateType == UpdateType.GROUPS
                || updateType == UpdateType.ORGANIZATIONS) {
            onEdt(this::refreshConversationStatus);
        }
    }

    private void addEntry(Entry entry) {
        onEdt(() -> {
            if (closed) return;
            if (loading) {
                pending.add(entry);
                return;
            }
            boolean followMessages = isAtBottom();
            appendEntry(entry);
            messageList.revalidate();
            messageList.repaint();
            if (followMessages) scrollToBottom();
        });
    }

    public void setConversationActive(boolean active) {
        onEdt(() -> {
            if (closed) return;
            this.active = active;
            if (active) model.markMessagesAsRead(groupChat, teamChat, targetId);
        });
    }

    public void requestComposerFocus() { onEdt(messageInput::requestFocusInWindow); }

    public void displayMessage(String message) { addEntry(new Entry("", "", message)); }
    public void addMessage(String message) { displayMessage(message); }
    public void clearMessageInput() {
        onEdt(() -> {
            messageInput.setText("");
            messageInput.requestFocusInWindow();
        });
    }
    public void showError(String error) {
        onEdt(() -> {
            statusLabel.setForeground(DANGER);
            statusLabel.setText(error);
            statusLabel.setToolTipText(error);
        });
    }
    public void showMessage(String message) { updateStatus(message); }
    public void updateStatus(String status) {
        onEdt(() -> {
            statusLabel.setForeground(MUTED);
            statusLabel.setText(status);
            statusLabel.setToolTipText(status);
        });
    }
    public void updateUserList() { onEdt(this::refreshConversationStatus); }
    public void updateGroupList() { onEdt(this::refreshConversationStatus); }
    public boolean isGroupChat() { return groupChat; }
    public boolean isTeamChat() { return teamChat; }
    public String getTargetId() { return targetId; }

    public void dispose() {
        onEdt(() -> {
            if (closed) return;
            closed = true;
            if (imagePreview != null) imagePreview.dispose();
            pending.clear();
            model.removeObserver(this);
            controller.removeChatView(this);
            Container parent = getParent();
            if (parent != null) {
                parent.remove(this);
                parent.revalidate();
                parent.repaint();
            }
        });
    }

    private static void onEdt(Runnable run) {
        if (SwingUtilities.isEventDispatchThread()) run.run();
        else SwingUtilities.invokeLater(run);
    }

    private record Entry(String time, String sender, String text) {}
    private record MessageKey(String sender, String text) {}
}
