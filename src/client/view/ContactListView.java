package client.view;

import client.controller.ChatController;
import client.model.ClientModel;
import client.model.ClientModel.ModelObserver;
import client.model.ClientModel.UpdateType;
import client.view.chat.MessageContent;
import com.formdev.flatlaf.FlatClientProperties;
import info.Chat_info;
import info.Group_info;
import info.Org_info;
import ui.AppTheme;
import ui.Avatar;
import ui.MessageNotification;
import ui.PillLabel;
import ui.RoundedPanel;
import ui.Toast;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * 联系人主窗口：支持搜索过滤、未读徽章、选人群聊创建、统一传输入口与账号退出。
 */
public class ContactListView extends JFrame implements ModelObserver {
    private static final long serialVersionUID = 1L;

    private final ChatController controller;
    private final ClientModel model;
    private final String currentUsername;

    private JTabbedPane tabbedPane;
    private JTextField searchField;

    private JList<String> userList;
    private DefaultListModel<String> userListModel;
    private CardLayout userCards;
    private JPanel userCardContainer;
    private JLabel userEmptyLabel;

    private JList<GroupItem> groupList;
    private DefaultListModel<GroupItem> groupListModel;
    private CardLayout groupCards;
    private JPanel groupCardContainer;
    private JLabel groupEmptyLabel;

    private JList<TeamItem> teamList;
    private DefaultListModel<TeamItem> teamListModel;
    private JButton viewInvitationsButton;

    private JLabel currentUserLabel;
    private JLabel connectionInfoLabel;
    private PillLabel onlineCountBadge;
    private JLabel statusLabel;
    private String connectionHostPort = "";

    private final Map<String, ChatView> privateChatWindows = new HashMap<>();
    private final Map<Integer, ChatView> groupChatWindows = new HashMap<>();
    private final Map<Integer, ChatView> teamChatWindows = new HashMap<>();

    public ContactListView(ChatController controller, ClientModel model, String username) {
        this.controller = controller;
        this.model = model;
        this.currentUsername = username;

        setTitle("聊天室 - 联系人");
        setSize(360, 680);
        setMinimumSize(new Dimension(320, 520));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initComponents();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeAllChatWindows();
                controller.logout();
            }
        });
    }

    private void onEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    private void initComponents() {
        JPanel mainPanel = new JPanel(new BorderLayout(0, 8));
        mainPanel.setBackground(AppTheme.BG);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 8, 10));

        JPanel topSection = new JPanel(new BorderLayout(0, 8));
        topSection.setOpaque(false);
        topSection.add(createTopPanel(), BorderLayout.NORTH);
        topSection.add(createSearchBar(), BorderLayout.SOUTH);

        tabbedPane = new JTabbedPane(JTabbedPane.TOP);
        tabbedPane.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_TYPE,
            FlatClientProperties.TABBED_PANE_TAB_TYPE_CARD);
        tabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_INSETS, new Insets(6, 10, 6, 10));

        tabbedPane.addTab("联系人 (0)", createUserListPanel());
        tabbedPane.addTab("群聊 (0)", createGroupListPanel());
        tabbedPane.addTab("小组 (0)", createTeamListPanel());

        JPanel southContainer = new JPanel(new BorderLayout(0, 4));
        southContainer.setOpaque(false);
        southContainer.add(createBottomPanel(), BorderLayout.CENTER);

        statusLabel = new JLabel("在线");
        statusLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        statusLabel.setForeground(AppTheme.TEXT_MUTED);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        southContainer.add(statusLabel, BorderLayout.SOUTH);

        mainPanel.add(topSection, BorderLayout.NORTH);
        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        mainPanel.add(southContainer, BorderLayout.SOUTH);

        setContentPane(mainPanel);
    }

    private JPanel createTopPanel() {
        RoundedPanel card = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(10, 0));
        card.setBorderColor(AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        Avatar avatar = new Avatar(currentUsername, 44);
        avatar.setOnline(true);

        JPanel infoPanel = new JPanel(new BorderLayout(0, 2));
        infoPanel.setOpaque(false);

        currentUserLabel = new JLabel(currentUsername);
        currentUserLabel.setFont(AppTheme.uiFont(Font.BOLD, 15f));
        currentUserLabel.setForeground(AppTheme.TEXT);

        connectionInfoLabel = new JLabel("\u25cf 在线");
        connectionInfoLabel.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
        connectionInfoLabel.setForeground(AppTheme.SUCCESS);

        infoPanel.add(currentUserLabel, BorderLayout.NORTH);
        infoPanel.add(connectionInfoLabel, BorderLayout.SOUTH);

        onlineCountBadge = new PillLabel("在线 0 人", AppTheme.SUCCESS_SOFT, new Color(0x06, 0x5F, 0x46));
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
        badgeWrap.setOpaque(false);
        badgeWrap.add(onlineCountBadge);

        card.add(avatar, BorderLayout.WEST);
        card.add(infoPanel, BorderLayout.CENTER);
        card.add(badgeWrap, BorderLayout.EAST);
        return card;
    }

    private JPanel createSearchBar() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        searchField = new JTextField();
        searchField.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        searchField.setPreferredSize(new Dimension(0, 34));
        AppTheme.placeholder(searchField, "搜索联系人 / 群聊");
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, Boolean.TRUE);
        if (AppTheme.isFlatLafActive()) {
            try {
                searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                    new com.formdev.flatlaf.icons.FlatSearchIcon());
            } catch (Throwable ignored) {
            }
        }
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override
            public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override
            public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        panel.add(searchField, BorderLayout.CENTER);
        return panel;
    }

    private void applyFilter() {
        updateUserList();
        updateGroupList();
    }

    private String searchKeyword() {
        if (searchField == null) {
            return "";
        }
        return searchField.getText().trim().toLowerCase(Locale.ROOT);
    }

    private JPanel createUserListPanel() {
        RoundedPanel panel = new RoundedPanel(12, AppTheme.CARD, new BorderLayout());
        panel.setBorderColor(AppTheme.BORDER);
        panel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        userListModel = new DefaultListModel<>();
        userList = new JList<>(userListModel);
        userList.setCellRenderer(new ContactListCellRenderer());
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setFixedCellHeight(56);
        userList.setBackground(AppTheme.CARD);

        userList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    openSelectedUser();
                }
            }
            @Override
            public void mousePressed(MouseEvent e) { maybeShowUserPopup(e); }
            @Override
            public void mouseReleased(MouseEvent e) { maybeShowUserPopup(e); }
        });
        userList.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openPrivate");
        userList.getActionMap().put("openPrivate", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { openSelectedUser(); }
        });

        JScrollPane scrollPane = new JScrollPane(userList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        userEmptyLabel = new JLabel("暂无其他在线用户", SwingConstants.CENTER);
        userEmptyLabel.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        userEmptyLabel.setForeground(AppTheme.TEXT_MUTED);

        userCards = new CardLayout();
        userCardContainer = new JPanel(userCards);
        userCardContainer.setOpaque(false);
        userCardContainer.add(scrollPane, "list");
        userCardContainer.add(userEmptyLabel, "empty");

        panel.add(userCardContainer, BorderLayout.CENTER);
        return panel;
    }

    private void openSelectedUser() {
        String selectedUser = userList.getSelectedValue();
        if (selectedUser != null && !selectedUser.equals(currentUsername)) {
            openPrivateChat(selectedUser);
        }
    }

    private void maybeShowUserPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int idx = userList.locationToIndex(e.getPoint());
        if (idx < 0) {
            return;
        }
        userList.setSelectedIndex(idx);
        String user = userList.getSelectedValue();
        if (user == null || user.equals(currentUsername)) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JMenuItem chatItem = new JMenuItem("发起私聊");
        chatItem.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        chatItem.addActionListener(ev -> openPrivateChat(user));
        menu.add(chatItem);
        menu.show(userList, e.getX(), e.getY());
    }

    private JPanel createGroupListPanel() {
        RoundedPanel panel = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 6));
        panel.setBorderColor(AppTheme.BORDER);
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 6, 8));

        JButton createGroupButton = new JButton("＋ 发起群聊");
        AppTheme.primary(createGroupButton);
        createGroupButton.setPreferredSize(new Dimension(0, 34));
        createGroupButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        createGroupButton.addActionListener(e -> showCreateGroupDialog());

        groupListModel = new DefaultListModel<>();
        groupList = new JList<>(groupListModel);
        groupList.setCellRenderer(new GroupListCellRenderer());
        groupList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        groupList.setFixedCellHeight(56);
        groupList.setBackground(AppTheme.CARD);

        groupList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    openSelectedGroup();
                }
            }
            @Override
            public void mousePressed(MouseEvent e) { maybeShowGroupPopup(e); }
            @Override
            public void mouseReleased(MouseEvent e) { maybeShowGroupPopup(e); }
        });
        groupList.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openGroup");
        groupList.getActionMap().put("openGroup", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) { openSelectedGroup(); }
        });

        JScrollPane scrollPane = new JScrollPane(groupList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        groupEmptyLabel = new JLabel("暂无群聊，点击上方按钮创建", SwingConstants.CENTER);
        groupEmptyLabel.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        groupEmptyLabel.setForeground(AppTheme.TEXT_MUTED);

        groupCards = new CardLayout();
        groupCardContainer = new JPanel(groupCards);
        groupCardContainer.setOpaque(false);
        groupCardContainer.add(scrollPane, "list");
        groupCardContainer.add(groupEmptyLabel, "empty");

        panel.add(createGroupButton, BorderLayout.NORTH);
        panel.add(groupCardContainer, BorderLayout.CENTER);
        return panel;
    }

    private void openSelectedGroup() {
        GroupItem selectedGroup = groupList.getSelectedValue();
        if (selectedGroup != null) {
            openGroupChat(selectedGroup);
        }
    }

    private void maybeShowGroupPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int idx = groupList.locationToIndex(e.getPoint());
        if (idx < 0) {
            return;
        }
        groupList.setSelectedIndex(idx);
        GroupItem group = groupList.getSelectedValue();
        if (group == null) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JMenuItem openItem = new JMenuItem("打开群聊");
        openItem.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        openItem.addActionListener(ev -> openGroupChat(group));
        JMenuItem membersItem = new JMenuItem("查看成员");
        membersItem.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        membersItem.addActionListener(ev -> openGroupChat(group));
        menu.add(openItem);
        menu.add(membersItem);
        menu.show(groupList, e.getX(), e.getY());
    }

    private JPanel createTeamListPanel() {
        RoundedPanel panel = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 6));
        panel.setBorderColor(AppTheme.BORDER);
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 6, 8));

        JPanel header = new JPanel(new BorderLayout(0, 6));
        header.setOpaque(false);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttonPanel.setOpaque(false);

        JButton createTeamButton = new JButton("创建小组");
        AppTheme.secondary(createTeamButton);
        createTeamButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        createTeamButton.addActionListener(e -> controller.showCreateTeamDialog());

        viewInvitationsButton = new JButton("查看邀请");
        AppTheme.secondary(viewInvitationsButton);
        viewInvitationsButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        viewInvitationsButton.addActionListener(e -> controller.showTeamInvitationsView());

        buttonPanel.add(createTeamButton);
        buttonPanel.add(viewInvitationsButton);

        JLabel hintLabel = new JLabel("扩展功能：小组内仅支持文字消息");
        hintLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        hintLabel.setForeground(AppTheme.TEXT_MUTED);
        hintLabel.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));

        header.add(buttonPanel, BorderLayout.NORTH);
        header.add(hintLabel, BorderLayout.SOUTH);

        teamListModel = new DefaultListModel<>();
        teamList = new JList<>(teamListModel);
        teamList.setCellRenderer(new TeamListCellRenderer());
        teamList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        teamList.setFixedCellHeight(56);
        teamList.setBackground(AppTheme.CARD);
        teamList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
                    TeamItem selectedTeam = teamList.getSelectedValue();
                    if (selectedTeam != null) {
                        openTeamChat(selectedTeam);
                    }
                }
            }
        });
        teamList.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openTeam");
        teamList.getActionMap().put("openTeam", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                TeamItem selectedTeam = teamList.getSelectedValue();
                if (selectedTeam != null) {
                    openTeamChat(selectedTeam);
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(teamList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        panel.add(header, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createBottomPanel() {
        RoundedPanel panel = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(6, 0));
        panel.setBorderColor(AppTheme.BORDER);
        panel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        leftActions.setOpaque(false);

        JButton transferButton = new JButton("传输");
        AppTheme.ghost(transferButton);
        transferButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        transferButton.addActionListener(e -> TransferCenter.showCenter());

        JButton settingsButton = new JButton("设置");
        AppTheme.ghost(settingsButton);
        settingsButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        settingsButton.addActionListener(e -> showSettingsDialog());

        leftActions.add(transferButton);
        leftActions.add(settingsButton);

        JButton logoutButton = new JButton("退出登录");
        AppTheme.danger(logoutButton);
        logoutButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logoutButton.addActionListener(e -> {
            closeAllChatWindows();
            controller.logout();
        });

        panel.add(leftActions, BorderLayout.WEST);
        panel.add(logoutButton, BorderLayout.EAST);
        return panel;
    }

    private void showSettingsDialog() {
        JDialog dialog = new JDialog(this, "设置与环境信息", true);
        dialog.setSize(430, 380);
        dialog.setLocationRelativeTo(this);
        dialog.setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(AppTheme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JPanel cards = new JPanel();
        cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
        cards.setOpaque(false);

        RoundedPanel infoCard = new RoundedPanel(12, AppTheme.CARD, new GridBagLayout());
        infoCard.setBorderColor(AppTheme.BORDER);
        infoCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(5, 4, 5, 10);
        gbc.gridy = 0;

        addSettingRow(infoCard, gbc, 0, "当前账号", currentUsername);
        addSettingRow(infoCard, gbc, 1, "连接服务端",
            connectionHostPort.isEmpty() ? "已连接" : connectionHostPort);
        addSettingRow(infoCard, gbc, 2, "当前在线人数", model.getOnlineUsers().size() + " 人");
        addSettingRow(infoCard, gbc, 3, "本地数据目录", System.getProperty("user.dir"));

        RoundedPanel notifyCard = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 6));
        notifyCard.setBorderColor(AppTheme.BORDER);
        notifyCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JLabel notifyTitle = new JLabel("消息提醒设置");
        notifyTitle.setFont(AppTheme.uiFont(Font.BOLD, 13f));
        notifyTitle.setForeground(AppTheme.TEXT);

        JPanel checksPanel = new JPanel();
        checksPanel.setLayout(new BoxLayout(checksPanel, BoxLayout.Y_AXIS));
        checksPanel.setOpaque(false);

        JCheckBox soundCheck = new JCheckBox("收到新消息时播放提示音", MessageNotification.isSoundEnabled());
        soundCheck.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        soundCheck.setForeground(AppTheme.TEXT_BODY);
        soundCheck.setOpaque(false);
        soundCheck.addActionListener(e -> MessageNotification.setSoundEnabled(soundCheck.isSelected()));

        JCheckBox popupCheck = new JCheckBox("收到新消息时弹出右下角提醒", MessageNotification.isPopupEnabled());
        popupCheck.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        popupCheck.setForeground(AppTheme.TEXT_BODY);
        popupCheck.setOpaque(false);
        popupCheck.addActionListener(e -> MessageNotification.setPopupEnabled(popupCheck.isSelected()));

        checksPanel.add(soundCheck);
        checksPanel.add(popupCheck);

        notifyCard.add(notifyTitle, BorderLayout.NORTH);
        notifyCard.add(checksPanel, BorderLayout.CENTER);

        cards.add(infoCard);
        cards.add(javax.swing.Box.createVerticalStrut(10));
        cards.add(notifyCard);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRow.setOpaque(false);

        JButton openDirBtn = new JButton("打开数据目录");
        AppTheme.secondary(openDirBtn);
        openDirBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        openDirBtn.addActionListener(e -> openDataDirectory(dialog));

        JButton closeBtn = new JButton("关闭");
        AppTheme.primary(closeBtn);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> dialog.dispose());

        btnRow.add(openDirBtn);
        btnRow.add(closeBtn);

        root.add(cards, BorderLayout.CENTER);
        root.add(btnRow, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    private void addSettingRow(JPanel panel, GridBagConstraints gbc, int row, String label, String value) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        JLabel k = new JLabel(label + ":");
        k.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        k.setForeground(AppTheme.TEXT_MUTED);
        panel.add(k, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        JLabel v = new JLabel(value);
        v.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        v.setForeground(AppTheme.TEXT);
        v.setToolTipText(value);
        panel.add(v, gbc);
    }

    private void openDataDirectory(JDialog parent) {
        File dir = new File(System.getProperty("user.dir"));
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                if (!Desktop.isDesktopSupported()) {
                    throw new UnsupportedOperationException("当前环境不支持打开目录");
                }
                Desktop.getDesktop().open(dir);
                return null;
            }
            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception ex) {
                    Toast.show(parent, "无法打开目录：" + ex.getMessage(), Toast.Kind.ERROR);
                }
            }
        }.execute();
    }

    private void showCreateGroupDialog() {
        JDialog dialog = new JDialog(this, "发起群聊", true);
        dialog.setSize(380, 460);
        dialog.setLocationRelativeTo(this);
        dialog.setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(AppTheme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // 群名输入卡
        JPanel nameSection = new JPanel(new BorderLayout(0, 6));
        nameSection.setOpaque(false);
        JLabel nameLbl = new JLabel("群聊名称");
        nameLbl.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        nameLbl.setForeground(AppTheme.TEXT_BODY);

        JTextField groupNameField = new JTextField();
        groupNameField.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        groupNameField.setPreferredSize(new Dimension(0, 36));
        AppTheme.placeholder(groupNameField, "请输入群聊名称，例如：计网实验组");
        nameSection.add(nameLbl, BorderLayout.NORTH);
        nameSection.add(groupNameField, BorderLayout.SOUTH);

        // 成员勾选卡
        RoundedPanel membersCard = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(0, 6));
        membersCard.setBorderColor(AppTheme.BORDER);
        membersCard.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel membersHeader = new JPanel(new BorderLayout());
        membersHeader.setOpaque(false);
        JLabel membersTitle = new JLabel("选择在线群成员");
        membersTitle.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        membersTitle.setForeground(AppTheme.TEXT_BODY);

        JPanel quickBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        quickBtns.setOpaque(false);
        JButton selectAllBtn = new JButton("全选");
        JButton clearAllBtn = new JButton("清空");
        AppTheme.ghost(selectAllBtn);
        AppTheme.ghost(clearAllBtn);
        selectAllBtn.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
        clearAllBtn.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
        quickBtns.add(selectAllBtn);
        quickBtns.add(clearAllBtn);
        membersHeader.add(membersTitle, BorderLayout.WEST);
        membersHeader.add(quickBtns, BorderLayout.EAST);

        JPanel checkListPanel = new JPanel();
        checkListPanel.setLayout(new BoxLayout(checkListPanel, BoxLayout.Y_AXIS));
        checkListPanel.setBackground(AppTheme.CARD);

        List<String> onlineOthers = new ArrayList<>();
        for (String user : model.getOnlineUsers()) {
            if (!user.equals(currentUsername)) {
                onlineOthers.add(user);
            }
        }
        onlineOthers.sort(String.CASE_INSENSITIVE_ORDER);

        List<JCheckBox> checkBoxes = new ArrayList<>();
        if (onlineOthers.isEmpty()) {
            JLabel noneLabel = new JLabel("当前没有其他在线用户");
            noneLabel.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
            noneLabel.setForeground(AppTheme.TEXT_MUTED);
            noneLabel.setBorder(BorderFactory.createEmptyBorder(24, 8, 24, 8));
            checkListPanel.add(noneLabel);
            selectAllBtn.setEnabled(false);
            clearAllBtn.setEnabled(false);
        } else {
            for (String user : onlineOthers) {
                JCheckBox cb = new JCheckBox(user + " (在线)");
                cb.setActionCommand(user);
                cb.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
                cb.setForeground(AppTheme.TEXT);
                cb.setOpaque(false);
                cb.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
                checkBoxes.add(cb);
                checkListPanel.add(cb);
            }
        }

        JScrollPane scrollPane = new JScrollPane(checkListPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        JLabel countLabel = new JLabel("已选 0 人 · 至少选择 2 名在线成员");
        countLabel.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
        countLabel.setForeground(AppTheme.DANGER);

        membersCard.add(membersHeader, BorderLayout.NORTH);
        membersCard.add(scrollPane, BorderLayout.CENTER);
        membersCard.add(countLabel, BorderLayout.SOUTH);

        // 底部按钮
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonPanel.setOpaque(false);
        JButton cancelButton = new JButton("取消");
        AppTheme.secondary(cancelButton);
        JButton createButton = new JButton("创建群聊");
        AppTheme.primary(createButton);
        createButton.setEnabled(false);

        Runnable refreshValidation = () -> {
            int selected = 0;
            for (JCheckBox cb : checkBoxes) {
                if (cb.isSelected()) {
                    selected++;
                }
            }
            boolean nameOk = !groupNameField.getText().trim().isEmpty();
            boolean countOk = selected >= 2;
            countLabel.setText("已选 " + selected + " 人 · 至少选择 2 名在线成员");
            countLabel.setForeground(countOk ? AppTheme.SUCCESS : AppTheme.DANGER);
            createButton.setEnabled(nameOk && countOk);
        };

        for (JCheckBox cb : checkBoxes) {
            cb.addActionListener(e -> refreshValidation.run());
        }
        groupNameField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshValidation.run(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshValidation.run(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshValidation.run(); }
        });

        selectAllBtn.addActionListener(e -> {
            for (JCheckBox cb : checkBoxes) {
                cb.setSelected(true);
            }
            refreshValidation.run();
        });
        clearAllBtn.addActionListener(e -> {
            for (JCheckBox cb : checkBoxes) {
                cb.setSelected(false);
            }
            refreshValidation.run();
        });

        cancelButton.addActionListener(e -> dialog.dispose());
        createButton.addActionListener(e -> {
            String groupName = groupNameField.getText().trim();
            ArrayList<String> members = new ArrayList<>();
            for (JCheckBox cb : checkBoxes) {
                if (cb.isSelected()) {
                    members.add(cb.getActionCommand());
                }
            }
            if (groupName.isEmpty() || members.size() < 2) {
                return;
            }
            if (!members.contains(currentUsername)) {
                members.add(currentUsername);
            }
            controller.createGroup(groupName, members);
            dialog.dispose();
            Toast.show(this, "已提交建群请求", Toast.Kind.INFO);
        });

        buttonPanel.add(cancelButton);
        buttonPanel.add(createButton);

        root.add(nameSection, BorderLayout.NORTH);
        root.add(membersCard, BorderLayout.CENTER);
        root.add(buttonPanel, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    public void setConnectionInfo(String hostPort) {
        onEdt(() -> {
            this.connectionHostPort = hostPort == null ? "" : hostPort;
            if (connectionInfoLabel != null) {
                connectionInfoLabel.setText(
                    this.connectionHostPort.isEmpty() ? "\u25cf 在线" : "\u25cf 在线 · " + this.connectionHostPort
                );
            }
        });
    }

    public void notifyInfo(String text) {
        onEdt(() -> {
            updateStatus(text);
            Toast.show(this, text, Toast.Kind.SUCCESS);
        });
    }

    public void openPrivateChat(String username) {
        if (privateChatWindows.containsKey(username)) {
            ChatView chatView = privateChatWindows.get(username);
            chatView.setVisible(true);
            chatView.toFront();
            chatView.requestFocus();
            model.markMessagesAsRead(false, username);
        } else {
            ChatView chatView = new ChatView(controller, model, false, username, username, false);
            chatView.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    privateChatWindows.remove(username);
                }
            });
            privateChatWindows.put(username, chatView);
            chatView.setVisible(true);
            model.markMessagesAsRead(false, username);
        }
    }

    public void openGroupChat(GroupItem group) {
        int groupId = group.getId();
        if (groupChatWindows.containsKey(groupId)) {
            ChatView chatView = groupChatWindows.get(groupId);
            chatView.setVisible(true);
            chatView.toFront();
            chatView.requestFocus();
            model.markMessagesAsRead(true, String.valueOf(groupId));
        } else {
            ChatView chatView = new ChatView(controller, model, true, String.valueOf(groupId), group.getName(), false);
            chatView.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    groupChatWindows.remove(groupId);
                }
            });
            groupChatWindows.put(groupId, chatView);
            chatView.setVisible(true);
            model.markMessagesAsRead(true, String.valueOf(groupId));
        }
    }

    public void openTeamChat(TeamItem team) {
        int teamId = team.getId();
        if (teamChatWindows.containsKey(teamId)) {
            ChatView chatView = teamChatWindows.get(teamId);
            chatView.setVisible(true);
            chatView.toFront();
            chatView.requestFocus();
            model.markTeamMessagesAsRead(teamId);
        } else {
            ChatView chatView = new ChatView(controller, model, true, String.valueOf(teamId), team.getName(), true);
            chatView.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    teamChatWindows.remove(teamId);
                }
            });
            teamChatWindows.put(teamId, chatView);
            chatView.setVisible(true);
            model.markTeamMessagesAsRead(teamId);
        }
    }

    public void closeAllChatWindows() {
        for (ChatView chatView : new ArrayList<>(privateChatWindows.values())) {
            chatView.dispose();
        }
        privateChatWindows.clear();

        for (ChatView chatView : new ArrayList<>(groupChatWindows.values())) {
            chatView.dispose();
        }
        groupChatWindows.clear();

        for (ChatView chatView : new ArrayList<>(teamChatWindows.values())) {
            chatView.dispose();
        }
        teamChatWindows.clear();
    }

    public void updateUserList() {
        onEdt(() -> {
            String previousSelected = userList.getSelectedValue();
            String keyword = searchKeyword();

            ArrayList<String> online = model.getOnlineUsers();
            if (online == null) {
                online = new ArrayList<>();
            }

            if (onlineCountBadge != null) {
                onlineCountBadge.setText("在线 " + online.size() + " 人");
            }

            List<String> sorted = new ArrayList<>(online);
            sorted.sort((a, b) -> {
                if (a.equals(currentUsername)) return -1;
                if (b.equals(currentUsername)) return 1;
                return a.compareToIgnoreCase(b);
            });

            userListModel.clear();
            for (String user : sorted) {
                if (keyword.isEmpty() || user.toLowerCase(Locale.ROOT).contains(keyword)) {
                    userListModel.addElement(user);
                }
            }

            if (userListModel.isEmpty()) {
                userEmptyLabel.setText(keyword.isEmpty() ? "暂无在线用户" : "没有匹配的联系人");
                userCards.show(userCardContainer, "empty");
            } else {
                userCards.show(userCardContainer, "list");
                if (previousSelected != null) {
                    int idx = userListModel.indexOf(previousSelected);
                    if (idx >= 0) {
                        userList.setSelectedIndex(idx);
                    }
                }
            }
            refreshUnreadIndicators();
        });
    }

    public void updateGroupList() {
        onEdt(() -> {
            GroupItem previousSelected = groupList.getSelectedValue();
            Integer previousId = previousSelected == null ? null : previousSelected.getId();
            String keyword = searchKeyword();

            Map<Integer, Group_info> groups = model.getGroups();

            groupListModel.clear();
            if (groups != null) {
                List<Group_info> list = new ArrayList<>(groups.values());
                list.sort(Comparator.comparing(g -> g.get_Group_name() == null ? "" : g.get_Group_name(),
                    String.CASE_INSENSITIVE_ORDER));
                for (Group_info group : list) {
                    String name = group.get_Group_name() == null ? "" : group.get_Group_name();
                    if (keyword.isEmpty() || name.toLowerCase(Locale.ROOT).contains(keyword)) {
                        groupListModel.addElement(new GroupItem(group));
                    }
                }
            }

            if (groupListModel.isEmpty()) {
                groupEmptyLabel.setText(keyword.isEmpty() ? "暂无群聊，点击上方按钮创建" : "没有匹配的群聊");
                groupCards.show(groupCardContainer, "empty");
            } else {
                groupCards.show(groupCardContainer, "list");
                if (previousId != null) {
                    for (int i = 0; i < groupListModel.size(); i++) {
                        if (groupListModel.get(i).getId() == previousId) {
                            groupList.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            }
            refreshUnreadIndicators();
        });
    }

    public void updateTeamList() {
        onEdt(() -> {
            TeamItem previousSelected = teamList.getSelectedValue();
            Integer previousId = previousSelected == null ? null : previousSelected.getId();

            teamListModel.clear();
            Map<Integer, Org_info> teams = model.getOrgs();
            if (teams != null) {
                for (Org_info team : teams.values()) {
                    teamListModel.addElement(new TeamItem(team));
                }
            }
            if (previousId != null) {
                for (int i = 0; i < teamListModel.size(); i++) {
                    if (teamListModel.get(i).getId() == previousId) {
                        teamList.setSelectedIndex(i);
                        break;
                    }
                }
            }
            refreshUnreadIndicators();
        });
    }

    private void refreshUnreadIndicators() {
        int onlineCount = model.getOnlineUsers() == null ? 0 : model.getOnlineUsers().size();
        int groupCount = model.getGroups() == null ? 0 : model.getGroups().size();
        int teamCount = model.getOrgs() == null ? 0 : model.getOrgs().size();

        int pUnread = model.getTotalUnreadCount("private:");
        int gUnread = model.getTotalUnreadCount("group:");
        int tUnread = model.getTotalUnreadCount("team:");

        if (tabbedPane != null) {
            tabbedPane.setTitleAt(0, pUnread > 0 ? "联系人 (" + onlineCount + ") [" + pUnread + "]" : "联系人 (" + onlineCount + ")");
            tabbedPane.setForegroundAt(0, pUnread > 0 ? AppTheme.DANGER : null);

            tabbedPane.setTitleAt(1, gUnread > 0 ? "群聊 (" + groupCount + ") [" + gUnread + "]" : "群聊 (" + groupCount + ")");
            tabbedPane.setForegroundAt(1, gUnread > 0 ? AppTheme.DANGER : null);

            tabbedPane.setTitleAt(2, tUnread > 0 ? "小组 (" + teamCount + ") [" + tUnread + "]" : "小组 (" + teamCount + ")");
            tabbedPane.setForegroundAt(2, tUnread > 0 ? AppTheme.DANGER : null);
        }

        int total = pUnread + gUnread + tUnread;
        setTitle(total > 0 ? "[" + total + "条未读] 聊天室 - 联系人" : "聊天室 - 联系人");
    }

    private void handleIncomingMessageNotification(Chat_info msg) {
        if (msg == null || msg.getFrom_username() == null || msg.getFrom_username().equals(currentUsername)) {
            return;
        }
        ChatView existing = null;
        if (msg.isType() && msg.isOrg()) {
            existing = teamChatWindows.get(msg.getGroup_id());
        } else if (msg.isType()) {
            existing = groupChatWindows.get(msg.getGroup_id());
        } else {
            existing = privateChatWindows.get(msg.getFrom_username());
        }
        if (existing != null && existing.isDisplayable() && existing.isVisible() && existing.isActive()) {
            return;
        }

        String summary = buildMessageSummary(msg.getText());
        String sender = msg.getFrom_username();

        if (msg.isType() && msg.isOrg()) {
            Org_info org = model.getOrgs().get(msg.getGroup_id());
            String title = org != null ? org.getOrg_name() : ("小组 " + msg.getGroup_id());
            String preview = sender + ": " + summary;
            updateStatus("新消息 · " + title + ": " + preview);
            MessageNotification.show(title, preview, "小组", title, () -> {
                if (org != null) {
                    openTeamChat(new TeamItem(org));
                }
            });
        } else if (msg.isType()) {
            Group_info group = model.getGroups().get(msg.getGroup_id());
            String title = group != null ? group.get_Group_name() : ("群聊 " + msg.getGroup_id());
            String preview = sender + ": " + summary;
            updateStatus("新消息 · " + title + ": " + preview);
            MessageNotification.show(title, preview, "群聊", title, () -> {
                if (group != null) {
                    openGroupChat(new GroupItem(group));
                }
            });
        } else {
            updateStatus("新消息 · " + sender + ": " + summary);
            MessageNotification.show(sender, summary, "私聊", sender, () -> openPrivateChat(sender));
        }
    }

    private String buildMessageSummary(String rawText) {
        MessageContent parsed = MessageContent.parse(rawText);
        if (parsed.kind == MessageContent.Kind.IMAGE) {
            return "[图片] " + (parsed.fileName == null ? "图片" : parsed.fileName);
        }
        if (parsed.kind == MessageContent.Kind.FILE) {
            return "[文件] " + (parsed.fileName == null ? "文件" : parsed.fileName);
        }
        String singleLine = (parsed.text == null ? "" : parsed.text).replaceAll("\\R+", " ").trim();
        if (singleLine.length() > 28) {
            return singleLine.substring(0, 27) + "…";
        }
        return singleLine;
    }

    private void updateInvitationStatus() {
        onEdt(() -> {
            List<Org_info> invitations = model.getPendingTeamInvitations();
            if (invitations != null && !invitations.isEmpty()) {
                viewInvitationsButton.setText("查看邀请 (" + invitations.size() + ")");
                viewInvitationsButton.setForeground(AppTheme.DANGER);
            } else {
                viewInvitationsButton.setText("查看邀请");
                viewInvitationsButton.setForeground(AppTheme.TEXT);
            }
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
        switch (updateType) {
            case USERS:
            case ALL_USERS:
                updateUserList();
                break;
            case GROUPS:
                updateGroupList();
                break;
            case CHAT:
                onEdt(() -> handleIncomingMessageNotification(model.getLastChatMessage()));
                updateUserList();
                updateGroupList();
                updateTeamList();
                break;
            case ORGANIZATIONS:
                updateTeamList();
                break;
            case TEAM_INVITATIONS:
                updateInvitationStatus();
                break;
            default:
                break;
        }
    }

    private class ContactListCellRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            String username = (String) value;
            boolean isSelf = username.equals(currentUsername);
            boolean isOnline = model.getOnlineUsers().contains(username);

            int unreadCount = 0;
            if (!isSelf) {
                unreadCount = model.getUnreadMessages(false, username).size();
            }
            boolean hasUnread = unreadCount > 0;

            JPanel panel = new JPanel(new BorderLayout(10, 0));
            panel.setBackground(isSelected ? AppTheme.ACCENT_SOFT : (hasUnread ? AppTheme.DANGER_SOFT : AppTheme.CARD));
            panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, isSelected ? AppTheme.ACCENT : new Color(0, 0, 0, 0)),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));

            Avatar avatar = new Avatar(username, 36);
            avatar.setOnline(isOnline);

            JPanel infoPanel = new JPanel(new BorderLayout(0, 2));
            infoPanel.setOpaque(false);

            JLabel nameLabel = new JLabel(isSelf ? username + " (我)" : username);
            nameLabel.setFont(AppTheme.uiFont(Font.BOLD, 13.5f));
            nameLabel.setForeground(isSelf ? AppTheme.ACCENT : AppTheme.TEXT);

            JLabel subLabel = new JLabel(hasUnread ? unreadCount + " 条未读消息" : (isOnline ? "在线" : "离线"));
            subLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
            subLabel.setForeground(hasUnread ? AppTheme.DANGER : (isOnline ? AppTheme.SUCCESS : AppTheme.TEXT_MUTED));

            infoPanel.add(nameLabel, BorderLayout.CENTER);
            infoPanel.add(subLabel, BorderLayout.SOUTH);

            panel.add(avatar, BorderLayout.WEST);
            panel.add(infoPanel, BorderLayout.CENTER);

            if (hasUnread) {
                PillLabel badge = new PillLabel(String.valueOf(unreadCount), AppTheme.DANGER, Color.WHITE);
                JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
                badgeWrap.setOpaque(false);
                badgeWrap.add(badge);
                panel.add(badgeWrap, BorderLayout.EAST);
            }

            return panel;
        }
    }

    private class GroupListCellRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            GroupItem group = (GroupItem) value;

            int unreadCount = model.getUnreadMessages(true, String.valueOf(group.getId())).size();
            boolean hasUnread = unreadCount > 0;

            JPanel panel = new JPanel(new BorderLayout(10, 0));
            panel.setBackground(isSelected ? AppTheme.ACCENT_SOFT : (hasUnread ? AppTheme.DANGER_SOFT : AppTheme.CARD));
            panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, isSelected ? AppTheme.ACCENT : new Color(0, 0, 0, 0)),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));

            Avatar icon = new Avatar(group.getName(), 36, true);

            JPanel infoPanel = new JPanel(new BorderLayout(0, 2));
            infoPanel.setOpaque(false);

            JLabel nameLabel = new JLabel(group.getName());
            nameLabel.setFont(AppTheme.uiFont(Font.BOLD, 13.5f));
            nameLabel.setForeground(AppTheme.TEXT);

            int memberSize = group.getGroupInfo().getMembers() == null ? 0 : group.getGroupInfo().getMembers().size();
            JLabel subLabel = new JLabel(hasUnread ? memberSize + " 名成员 · " + unreadCount + " 条新消息" : memberSize + " 名成员");
            subLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
            subLabel.setForeground(hasUnread ? AppTheme.DANGER : AppTheme.TEXT_MUTED);

            infoPanel.add(nameLabel, BorderLayout.CENTER);
            infoPanel.add(subLabel, BorderLayout.SOUTH);

            panel.add(icon, BorderLayout.WEST);
            panel.add(infoPanel, BorderLayout.CENTER);

            if (hasUnread) {
                PillLabel badge = new PillLabel(String.valueOf(unreadCount), AppTheme.DANGER, Color.WHITE);
                JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
                badgeWrap.setOpaque(false);
                badgeWrap.add(badge);
                panel.add(badgeWrap, BorderLayout.EAST);
            }

            return panel;
        }
    }

    private class TeamListCellRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            TeamItem team = (TeamItem) value;

            int unreadCount = model.getTeamUnreadMessages(team.getId()).size();
            boolean hasUnread = unreadCount > 0;

            JPanel panel = new JPanel(new BorderLayout(10, 0));
            panel.setBackground(isSelected ? AppTheme.ACCENT_SOFT : (hasUnread ? AppTheme.DANGER_SOFT : AppTheme.CARD));
            panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, isSelected ? AppTheme.ACCENT : new Color(0, 0, 0, 0)),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));

            Avatar icon = new Avatar(team.getName(), 36, true);

            JPanel infoPanel = new JPanel(new BorderLayout(0, 2));
            infoPanel.setOpaque(false);

            JLabel nameLabel = new JLabel(team.getName());
            nameLabel.setFont(AppTheme.uiFont(Font.BOLD, 13.5f));
            nameLabel.setForeground(AppTheme.TEXT);

            int memberSize = team.getTeamInfo().getMembers() == null ? 0 : team.getTeamInfo().getMembers().size();
            JLabel subLabel = new JLabel(hasUnread ? memberSize + " 名成员 · " + unreadCount + " 条新消息" : memberSize + " 名成员 · 小组");
            subLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
            subLabel.setForeground(hasUnread ? AppTheme.DANGER : AppTheme.TEXT_MUTED);

            infoPanel.add(nameLabel, BorderLayout.CENTER);
            infoPanel.add(subLabel, BorderLayout.SOUTH);

            panel.add(icon, BorderLayout.WEST);
            panel.add(infoPanel, BorderLayout.CENTER);

            if (hasUnread) {
                PillLabel badge = new PillLabel(String.valueOf(unreadCount), AppTheme.DANGER, Color.WHITE);
                JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
                badgeWrap.setOpaque(false);
                badgeWrap.add(badge);
                panel.add(badgeWrap, BorderLayout.EAST);
            }
            return panel;
        }
    }

    public static class GroupItem {
        private final Group_info groupInfo;

        public GroupItem(Group_info groupInfo) {
            this.groupInfo = groupInfo;
        }

        public int getId() {
            return groupInfo.get_Group_id();
        }

        public String getName() {
            return groupInfo.get_Group_name();
        }

        public Group_info getGroupInfo() {
            return groupInfo;
        }

        @Override
        public String toString() {
            return getName();
        }
    }

    public static class TeamItem {
        private final Org_info teamInfo;

        public TeamItem(Org_info teamInfo) {
            this.teamInfo = teamInfo;
        }

        public int getId() {
            return teamInfo.getOrg_id();
        }

        public String getName() {
            return teamInfo.getOrg_name();
        }

        public Org_info getTeamInfo() {
            return teamInfo;
        }

        public int getGroupId() {
            return teamInfo.getGroup_id();
        }

        @Override
        public String toString() {
            return getName();
        }
    }
}
