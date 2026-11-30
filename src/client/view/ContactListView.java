package client.view;

import client.controller.ChatController;
import client.model.ClientModel;
import client.model.ClientModel.ModelObserver;
import client.model.ClientModel.UpdateType;
import info.Group_info;
import info.Org_info;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import static client.view.UiTheme.*;

public class ContactListView extends JFrame implements ModelObserver {
    private static final String NO_CONVERSATION = "no-conversation";
    private final ChatController controller;
    private final ClientModel model;
    private final String currentUsername;
    private final Map<String, ChatView> conversations = new HashMap<>();
    private final DefaultListModel<String> userListModel = new DefaultListModel<>();
    private final DefaultListModel<GroupItem> groupListModel = new DefaultListModel<>();
    private final DefaultListModel<TeamItem> teamListModel = new DefaultListModel<>();
    private final JList<String> userList = sidebarList(userListModel);
    private final JList<GroupItem> groupList = sidebarList(groupListModel);
    private final JList<TeamItem> teamList = sidebarList(teamListModel);
    private final JLabel statusLabel = label("已连接", 12, Font.PLAIN, SUCCESS);
    private final JLabel onlineCount = label("", 13, Font.PLAIN, SUCCESS);
    private final JLabel userEmpty = label("", 14, Font.PLAIN, MUTED);
    private final JLabel groupEmpty = label("还没有群聊", 14, Font.PLAIN, MUTED);
    private final JLabel teamEmpty = label("还没有小组", 14, Font.PLAIN, MUTED);
    private final JTextField searchField = new JTextField();
    private final JButton createGroupButton = button("新建群聊", true);
    private final JButton viewInvitationsButton = button("小组邀请", false);
    private final CardLayout sectionLayout = new CardLayout();
    private final JPanel sections = panel(sectionLayout, SURFACE);
    private final CardLayout conversationLayout = new CardLayout();
    private final JPanel conversationDeck = panel(conversationLayout, BACKGROUND);
    private ChatView activeConversation;
    private JToggleButton groupNavigationTab;
    private GroupPicker groupPicker;

    public ContactListView(ChatController controller, ClientModel model, String username) {
        super("Socket 聊天室");
        this.controller = controller;
        this.model = model;
        this.currentUsername = username;
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setContentPane(createWorkspace());
        setSize(1080, 720);
        setMinimumSize(new Dimension(840, 550));
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                logout();
            }
        });
    }

    private JPanel createWorkspace() {
        JPanel workspace = panel(new BorderLayout(), BACKGROUND);
        workspace.add(createSidebar(), BorderLayout.WEST);
        conversationDeck.add(createEmptyConversation(), NO_CONVERSATION);
        conversationDeck.addContainerListener(new ContainerAdapter() {
            @Override public void componentRemoved(ContainerEvent event) {
                if (event.getChild() instanceof ChatView chat) forgetConversation(chat);
            }
        });
        workspace.add(conversationDeck, BorderLayout.CENTER);
        return workspace;
    }

    private JPanel createSidebar() {
        JPanel sidebar = panel(new BorderLayout(), SURFACE);
        sidebar.setPreferredSize(new Dimension(304, 0));
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, BORDER));

        JPanel header = panel(new BorderLayout(0, 14), SURFACE);
        header.setBorder(BorderFactory.createEmptyBorder(18, 16, 0, 16));
        JPanel identity = panel(new BorderLayout(11, 0), SURFACE);
        identity.add(avatar(currentUsername, 42), BorderLayout.WEST);
        JPanel heading = panel(new GridLayout(2, 1), SURFACE);
        heading.add(label("Socket 聊天室", 18, Font.BOLD, TEXT));
        JLabel username = label(currentUsername, 13, Font.PLAIN, MUTED);
        username.setToolTipText("当前用户 · " + currentUsername);
        heading.add(username);
        identity.add(heading, BorderLayout.CENTER);
        header.add(identity, BorderLayout.NORTH);

        JPanel navigation = panel(new GridLayout(1, 3, 6, 0), SURFACE);
        ButtonGroup tabs = new ButtonGroup();
        String[] names = {"在线用户", "群聊", "小组"};
        for (String name : names) {
            JToggleButton tab = new JToggleButton(name);
            tab.setFont(font(14, Font.BOLD));
            tab.setFocusPainted(false);
            tab.setOpaque(true);
            tab.setContentAreaFilled(false);
            tab.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            tab.addChangeListener(e -> styleTab(tab));
            tab.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { styleTab(tab); }
                @Override public void focusLost(FocusEvent e) { styleTab(tab); }
            });
            if (name.equals("群聊")) groupNavigationTab = tab;
            tabs.add(tab);
            tab.addActionListener(e -> sectionLayout.show(sections, name));
            tab.setSelected(name.equals(names[0]));
            styleTab(tab);
            navigation.add(tab);
        }
        header.add(navigation, BorderLayout.SOUTH);
        sidebar.add(header, BorderLayout.NORTH);

        sections.add(createUsersPanel(), names[0]);
        sections.add(createGroupsPanel(), names[1]);
        sections.add(createTeamsPanel(), names[2]);
        sidebar.add(sections, BorderLayout.CENTER);

        JPanel footer = panel(new BorderLayout(0, 9), SURFACE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER),
                BorderFactory.createEmptyBorder(10, 16, 13, 16)));
        JPanel actions = panel(new GridLayout(1, 2, 8, 0), SURFACE);
        JButton transferButton = button("传输中心", false);
        transferButton.addActionListener(e -> TransferProgress.showWindow(this));
        JButton logoutButton = button("退出登录", false);
        logoutButton.addActionListener(e -> logout());
        actions.add(transferButton);
        actions.add(logoutButton);
        footer.add(statusLabel, BorderLayout.NORTH);
        footer.add(actions, BorderLayout.SOUTH);
        sidebar.add(footer, BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel createEmptyConversation() {
        JPanel emptyPage = panel(new GridBagLayout(), BACKGROUND);
        JPanel emptyContent = panel(new GridLayout(2, 1, 0, 6), BACKGROUND);
        JLabel title = label("选择一个会话", 25, Font.BOLD, TEXT);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel hint = label("从左侧选择在线用户、群聊或小组。", 14, Font.PLAIN, MUTED);
        hint.setHorizontalAlignment(SwingConstants.CENTER);
        emptyContent.add(title);
        emptyContent.add(hint);
        emptyPage.add(emptyContent);
        return emptyPage;
    }

    private void styleTab(JToggleButton tab) {
        boolean selected = tab.isSelected();
        tab.setBackground(selected ? SURFACE_ALT : SURFACE);
        tab.setForeground(selected ? ACCENT : MUTED);
        tab.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, selected || tab.isFocusOwner() ? ACCENT : SURFACE),
                BorderFactory.createEmptyBorder(8, 0, 8, 0)));
    }

    private JPanel createUsersPanel() {
        JPanel tools = panel(new BorderLayout(0, 9), SURFACE);
        JPanel search = panel(new BorderLayout(8, 0), SURFACE);
        JLabel searchLabel = label("搜索", 13, Font.PLAIN, MUTED);
        searchLabel.setLabelFor(searchField);
        search.add(searchLabel, BorderLayout.WEST);
        search.add(searchField, BorderLayout.CENTER);
        styleInput(searchField);
        searchField.setToolTipText("按用户名筛选在线用户");
        onTextChange(searchField, this::refreshUsers);
        tools.add(search, BorderLayout.NORTH);
        tools.add(onlineCount, BorderLayout.SOUTH);

        configureList(userList, "在线用户", (list, name, index, selected, focus) -> {
            int unread = model.getUnreadMessages(false, name).size();
            return listRow(name, "在线", unread, selected, focus, true);
        });
        bindOpen(userList, this::openPrivateChat);

        createGroupButton.addActionListener(e -> showCreateGroupDialog());
        JButton newGroup = button("新建群聊", false);
        newGroup.addActionListener(e -> showCreateGroupDialog());
        return listPanel(tools, userList, userEmpty, newGroup);
    }

    private JPanel createGroupsPanel() {
        configureList(groupList, "群聊", (list, group, index, selected, focus) -> listRow(group.getName(),
                group.getGroupInfo().getMembers().size() + " 位成员",
                model.getUnreadMessages(true, String.valueOf(group.getId())).size(), selected, focus, false));
        bindOpen(groupList, this::openGroupChat);
        return listPanel(label("我的群聊", 17, Font.BOLD, TEXT), groupList, groupEmpty, createGroupButton);
    }

    private JPanel createTeamsPanel() {
        configureList(teamList, "小组", (list, team, index, selected, focus) -> listRow(team.getName(),
                team.getTeamInfo().getMembers().size() + " 位成员",
                model.getUnreadMessages(true, true, String.valueOf(team.getId())).size(), selected, focus, false));
        bindOpen(teamList, this::openTeamChat);
        JButton create = button("创建小组", false);
        create.addActionListener(e -> controller.showCreateTeamDialog());
        viewInvitationsButton.addActionListener(e -> controller.showTeamInvitationsView());
        return listPanel(label("群内小组", 17, Font.BOLD, TEXT), teamList, teamEmpty, create, viewInvitationsButton);
    }

    private JPanel listPanel(JComponent title, JList<?> list, JLabel empty, JButton... buttons) {
        JPanel body = panel(new BorderLayout(0, 8), SURFACE);
        body.setBorder(BorderFactory.createEmptyBorder(13, 16, 12, 16));
        body.add(title, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(list);
        styleScroll(scroll);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        CardLayout layout = new CardLayout();
        JPanel cards = panel(layout, SURFACE);
        empty.setHorizontalAlignment(SwingConstants.CENTER);
        cards.add(empty, "empty");
        cards.add(scroll, "list");
        Runnable refresh = () -> layout.show(cards, list.getModel().getSize() == 0 ? "empty" : "list");
        list.getModel().addListDataListener(new javax.swing.event.ListDataListener() {
            @Override public void intervalAdded(javax.swing.event.ListDataEvent e) { refresh.run(); }
            @Override public void intervalRemoved(javax.swing.event.ListDataEvent e) { refresh.run(); }
            @Override public void contentsChanged(javax.swing.event.ListDataEvent e) { refresh.run(); }
        });
        body.add(cards, BorderLayout.CENTER);
        JPanel actions = panel(new GridLayout(1, buttons.length, 8, 0), SURFACE);
        for (JButton button : buttons) actions.add(button);
        body.add(actions, BorderLayout.SOUTH);
        return body;
    }

    private static <T> void configureList(JList<T> list, String accessibleName, ListCellRenderer<T> renderer) {
        list.setBackground(SURFACE);
        list.setForeground(TEXT);
        list.setFixedCellHeight(60);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer);
        list.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        list.getAccessibleContext().setAccessibleName(accessibleName);
        ToolTipManager.sharedInstance().registerComponent(list);
    }

    private static <T> JList<T> sidebarList(ListModel<T> model) {
        return new JList<>(model) {
            @Override public boolean getScrollableTracksViewportWidth() {
                return true;
            }
        };
    }

    private static JPanel listRow(String name, String detail, int unread, boolean selected, boolean focus, boolean online) {
        JPanel row = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                if (!selected && !focus) return;
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(selected ? SURFACE_ALT : SURFACE);
                g.fillRoundRect(1, 2, getWidth() - 2, getHeight() - 4, 14, 14);
                if (focus) {
                    g.setColor(ACCENT);
                    g.drawRoundRect(1, 2, getWidth() - 3, getHeight() - 5, 14, 14);
                }
                g.dispose();
            }
        };
        row.setBackground(SURFACE);
        row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 9));
        row.add(rowAvatar(name, online), BorderLayout.WEST);
        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        text.add(label(name, 14, Font.BOLD, TEXT));
        text.add(label(detail, 12, Font.PLAIN, MUTED));
        row.add(text, BorderLayout.CENTER);
        String description = name + " · " + detail;
        if (unread > 0) {
            description += " · " + unread + " 条未读";
            JLabel badge = unreadBadge(unread);
            JPanel badgeHolder = new JPanel(new GridBagLayout());
            badgeHolder.setOpaque(false);
            badgeHolder.add(badge);
            row.add(badgeHolder, BorderLayout.EAST);
        }
        row.setToolTipText("会话 · " + description);
        row.getAccessibleContext().setAccessibleName(description);
        return row;
    }

    private static JComponent rowAvatar(String name, boolean online) {
        JPanel holder = new JPanel(new BorderLayout()) {
            @Override protected void paintChildren(Graphics graphics) {
                super.paintChildren(graphics);
                if (!online) return;
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int x = getWidth() - 12;
                int y = (getHeight() + 38) / 2 - 11;
                g.setColor(SURFACE);
                g.fillOval(x, y, 12, 12);
                g.setColor(SUCCESS);
                g.fillOval(x + 2, y + 2, 8, 8);
                g.dispose();
            }
        };
        holder.setOpaque(false);
        holder.add(avatar(name, 38));
        return holder;
    }

    private static JLabel unreadBadge(int count) {
        JLabel badge = new JLabel(count > 99 ? "99+" : String.valueOf(count), SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(ACCENT);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        badge.setFont(font(11, Font.BOLD));
        badge.setForeground(ON_ACCENT);
        badge.setBorder(BorderFactory.createEmptyBorder(3, 7, 3, 7));
        return badge;
    }

    private static <T> void bindOpen(JList<T> list, BiConsumer<T, Boolean> open) {
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open-conversation");
        list.getActionMap().put("open-conversation", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                T item = list.getSelectedValue();
                if (item != null) open.accept(item, true);
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int row = list.locationToIndex(e.getPoint());
                if (SwingUtilities.isLeftMouseButton(e)
                        && row >= 0 && list.getCellBounds(row, row).contains(e.getPoint())) {
                    list.setSelectedIndex(row);
                    open.accept(list.getModel().getElementAt(row), e.getClickCount() > 1);
                }
            }
        });
    }

    private static void onTextChange(JTextComponent field, Runnable run) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { run.run(); }
            @Override public void removeUpdate(DocumentEvent e) { run.run(); }
            @Override public void changedUpdate(DocumentEvent e) { run.run(); }
        });
    }

    private void logout() {
        closeAllChatWindows();
        controller.logout();
    }

    private void showCreateGroupDialog() {
        groupPicker = new GroupPicker();
        try {
            groupPicker.setVisible(true);
        } finally {
            groupPicker = null;
        }
    }

    private List<String> onlinePeers() {
        return model.getOnlineUsers().stream()
                .filter(name -> !currentUsername.equals(name))
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private void refreshUsers() {
        List<String> online = onlinePeers();
        String selected = userList.getSelectedValue();
        if (selected == null && activeConversation != null && !activeConversation.isGroupChat()) {
            selected = activeConversation.getTargetId();
        }
        String query = searchField.getText().strip().toLowerCase(Locale.ROOT);
        List<String> matches = online.stream().filter(name -> name.toLowerCase(Locale.ROOT).contains(query)).toList();
        onlineCount.setText(online.size() + " 人在线");
        userEmpty.setText(online.isEmpty() ? "暂无其他在线用户" : "没有匹配的用户");
        if (!java.util.Collections.list(userListModel.elements()).equals(matches)) {
            userListModel.clear();
            userListModel.addAll(matches);
            if (selected != null && matches.contains(selected)) userList.setSelectedValue(selected, true);
        } else {
            userList.repaint();
        }
        if (groupPicker != null) groupPicker.refreshPeers(online);
    }

    public void openPrivateChat(String username) {
        onEdt(() -> openPrivateChat(username, true));
    }

    private void openPrivateChat(String username, boolean focusComposer) {
        if (!onlinePeers().contains(username)) {
            updateStatus("该用户已离线");
            return;
        }
        userList.setSelectedValue(username, false);
        groupList.clearSelection();
        teamList.clearSelection();
        openChat(false, username, username, false, focusComposer);
    }

    public void openGroupChat(GroupItem group) {
        onEdt(() -> openGroupChat(group, true));
    }

    private void openGroupChat(GroupItem group, boolean focusComposer) {
        String id = String.valueOf(group.getId());
        userList.clearSelection();
        teamList.clearSelection();
        for (int index = 0; index < groupListModel.size(); index++) {
            if (groupListModel.getElementAt(index).getId() == group.getId()) {
                groupList.setSelectedIndex(index);
                break;
            }
        }
        openChat(true, id, group.getName(), false, focusComposer);
    }

    public void openTeamChat(TeamItem team) {
        onEdt(() -> openTeamChat(team, true));
    }

    private void openTeamChat(TeamItem team, boolean focusComposer) {
        String id = String.valueOf(team.getId());
        userList.clearSelection();
        groupList.clearSelection();
        for (int index = 0; index < teamListModel.size(); index++) {
            if (teamListModel.getElementAt(index).getId() == team.getId()) {
                teamList.setSelectedIndex(index);
                break;
            }
        }
        openChat(true, id, team.getName(), true, focusComposer);
    }

    private void openChat(boolean group, String id, String name, boolean team, boolean focusComposer) {
        String key = conversationKey(group, team, id);
        ChatView chat = conversations.get(key);
        if (chat == null) {
            chat = new ChatView(controller, model, group, id, name, team);
            conversations.put(key, chat);
            conversationDeck.add(chat, key);
        }
        if (activeConversation != chat) {
            if (activeConversation != null) activeConversation.setConversationActive(false);
            activeConversation = chat;
            conversationLayout.show(conversationDeck, key);
            chat.setConversationActive(true);
        }
        if (focusComposer) chat.requestComposerFocus();
    }

    private static String conversationKey(boolean group, boolean team, String id) {
        return (team ? "team:" : group ? "group:" : "private:") + id;
    }

    private void forgetConversation(ChatView chat) {
        String key = conversationKey(chat.isGroupChat(), chat.isTeamChat(), chat.getTargetId());
        conversations.remove(key, chat);
        if (activeConversation == chat) {
            activeConversation = null;
            conversationLayout.show(conversationDeck, NO_CONVERSATION);
            userList.clearSelection();
            groupList.clearSelection();
            teamList.clearSelection();
        }
    }

    public void closeAllChatWindows() {
        if (groupPicker != null) groupPicker.dispose();
        for (ChatView chat : List.copyOf(conversations.values())) chat.dispose();
        conversations.clear();
    }

    public void updateUserList() {
        onEdt(this::refreshUsers);
    }

    public void updateGroupList() {
        onEdt(() -> {
            GroupItem selected = groupList.getSelectedValue();
            List<GroupItem> groups = model.getGroups().values().stream()
                    .sorted(java.util.Comparator.comparing(Group_info::get_Group_name))
                    .map(GroupItem::new).toList();
            groupListModel.clear();
            groupListModel.addAll(groups);
            if (selected != null) groups.stream().filter(group -> group.getId() == selected.getId())
                    .findFirst().ifPresent(group -> groupList.setSelectedValue(group, true));
        });
    }

    public void updateTeamList() {
        onEdt(() -> {
            TeamItem selected = teamList.getSelectedValue();
            List<TeamItem> teams = model.getOrgs().values().stream()
                    .sorted(java.util.Comparator.comparing(Org_info::getOrg_name))
                    .map(TeamItem::new).toList();
            teamListModel.clear();
            teamListModel.addAll(teams);
            if (selected != null) teams.stream().filter(team -> team.getId() == selected.getId())
                    .findFirst().ifPresent(team -> teamList.setSelectedValue(team, true));
        });
    }

    public void showError(String error) {
        onEdt(() -> {
            statusLabel.setForeground(DANGER);
            statusLabel.setText(error);
            statusLabel.setToolTipText(error);
        });
    }

    public void showMessage(String message) {
        updateStatus(message);
    }

    public void updateStatus(String status) {
        onEdt(() -> {
            statusLabel.setForeground(SUCCESS);
            statusLabel.setText(status);
            statusLabel.setToolTipText(status);
        });
    }

    @Override public void onModelUpdate(UpdateType type) {
        switch (type) {
            case USERS, ALL_USERS -> updateUserList();
            case GROUPS -> updateGroupList();
            case CHAT -> onEdt(() -> {
                userList.repaint();
                groupList.repaint();
                teamList.repaint();
            });
            case ORGANIZATIONS -> updateTeamList();
            case TEAM_INVITATIONS -> onEdt(() -> {
                int count = model.getPendingTeamInvitations().size();
                viewInvitationsButton.setText(count == 0 ? "小组邀请" : "小组邀请 (" + count + ")");
            });
            default -> { }
        }
    }

    private static void onEdt(Runnable run) {
        if (SwingUtilities.isEventDispatchThread()) run.run();
        else SwingUtilities.invokeLater(run);
    }

    private final class GroupPicker extends JDialog {
        private final JTextField name = new JTextField();
        private final JPanel candidates = panel(new GridLayout(0, 1, 0, 2), BACKGROUND);
        private final Map<String, JCheckBox> choices = new LinkedHashMap<>();
        private final JLabel summary = label("", 13, Font.PLAIN, MUTED);
        private final JButton create = button("创建群聊", true);
        private List<String> peers = List.of();

        GroupPicker() {
            super(ContactListView.this, "新建群聊", true);
            JPanel content = panel(new BorderLayout(0, 13), SURFACE);
            content.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
            JPanel form = panel(new GridLayout(0, 1, 0, 7), SURFACE);
            JLabel nameLabel = label("群聊名称", 14, Font.BOLD, TEXT);
            nameLabel.setLabelFor(name);
            form.add(nameLabel);
            styleInput(name);
            form.add(name);
            form.add(label("在线成员 · 至少选择两人", 14, Font.BOLD, TEXT));
            content.add(form, BorderLayout.NORTH);

            JPanel candidateArea = panel(new BorderLayout(), BACKGROUND);
            candidateArea.add(candidates, BorderLayout.NORTH);
            JScrollPane scroll = new JScrollPane(candidateArea);
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setPreferredSize(new Dimension(350, 205));
            styleScroll(scroll);
            content.add(scroll, BorderLayout.CENTER);

            JPanel footer = panel(new BorderLayout(0, 9), SURFACE);
            footer.add(summary, BorderLayout.NORTH);
            JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 8, 0), SURFACE);
            JButton cancel = button("取消", false);
            cancel.addActionListener(e -> dispose());
            create.addActionListener(e -> submit());
            actions.add(cancel);
            actions.add(create);
            footer.add(actions, BorderLayout.SOUTH);
            content.add(footer, BorderLayout.SOUTH);

            setContentPane(content);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getRootPane().setDefaultButton(create);
            getRootPane().registerKeyboardAction(e -> dispose(),
                    KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
            onTextChange(name, this::updateSelection);
            refreshPeers(onlinePeers());
            pack();
            setMinimumSize(getSize());
            setLocationRelativeTo(ContactListView.this);
        }

        void refreshPeers(List<String> online) {
            if (!peers.equals(online) || candidates.getComponentCount() == 0) {
                Set<String> selected = choices.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                        .map(Map.Entry::getKey).collect(Collectors.toSet());
                peers = online;
                choices.clear();
                candidates.removeAll();
                for (String user : online) {
                    JCheckBox choice = new JCheckBox(user, selected.contains(user));
                    choice.putClientProperty("html.disable", true);
                    choice.setOpaque(false);
                    choice.setForeground(TEXT);
                    choice.setFont(font(14, Font.PLAIN));
                    choice.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
                    choice.addItemListener(e -> updateSelection());
                    choices.put(user, choice);
                    candidates.add(choice);
                }
                if (online.isEmpty()) {
                    JLabel empty = label("暂无其他在线用户", 13, Font.PLAIN, MUTED);
                    empty.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));
                    candidates.add(empty);
                }
                candidates.revalidate();
                candidates.repaint();
            }
            updateSelection();
        }

        private void updateSelection() {
            long count = choices.values().stream().filter(AbstractButton::isSelected).count();
            String groupName = name.getText().strip();
            boolean invalid = groupName.contains("|");
            String text = "已选 " + count + " 人";
            if (invalid) text = "群聊名称不能包含 |";
            else if (peers.size() < 2) text = "当前在线用户不足两人";
            summary.setText(text);
            summary.setForeground(invalid ? DANGER : MUTED);
            create.setEnabled(count >= 2 && !groupName.isEmpty() && !invalid);
        }

        private void submit() {
            refreshPeers(onlinePeers());
            if (!create.isEnabled()) return;
            List<String> members = new ArrayList<>();
            choices.forEach((user, checkbox) -> {
                if (checkbox.isSelected()) members.add(user);
            });
            members.add(currentUsername);
            dispose();
            sectionLayout.show(sections, "群聊");
            groupNavigationTab.setSelected(true);
            controller.createGroup(name.getText().strip(), members);
        }
    }

    public static class GroupItem {
        private final Group_info groupInfo;
        public GroupItem(Group_info groupInfo) { this.groupInfo = groupInfo; }
        public int getId() { return groupInfo.get_Group_id(); }
        public String getName() { return groupInfo.get_Group_name(); }
        public Group_info getGroupInfo() { return groupInfo; }
        @Override public String toString() { return getName(); }
    }

    public static class TeamItem {
        private final Org_info teamInfo;
        public TeamItem(Org_info teamInfo) { this.teamInfo = teamInfo; }
        public int getId() { return teamInfo.getOrg_id(); }
        public String getName() { return teamInfo.getOrg_name(); }
        public Org_info getTeamInfo() { return teamInfo; }
        public int getGroupId() { return teamInfo.getGroup_id(); }
        @Override public String toString() { return getName(); }
    }
}
