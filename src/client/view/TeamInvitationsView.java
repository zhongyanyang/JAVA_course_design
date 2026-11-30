package client.view;

import client.controller.ChatController;
import client.model.ClientModel;
import info.Group_info;
import info.Org_info;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TeamInvitationsView extends JDialog {
    private final ChatController controller;
    private final ClientModel model;
    private final JPanel mainPanel = new JPanel();
    private final List<JButton> acceptButtons = new ArrayList<>();

    public TeamInvitationsView(JFrame parent, ChatController controller, ClientModel model) {
        super(parent, "小组邀请", true);
        this.controller = controller;
        this.model = model;

        setContentPane(createContent());
        populateInvitations();
        setMinimumSize(new Dimension(385, 285));
        setSize(500, 445);
        setLocationRelativeTo(parent);
    }

    private JPanel createContent() {
        JPanel root = UiTheme.panel(new BorderLayout(0, 14), UiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        root.add(UiTheme.label("小组邀请", 23, Font.BOLD, UiTheme.TEXT), BorderLayout.NORTH);

        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBackground(UiTheme.SURFACE);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 2, 10));
        JScrollPane scrollPane = new JScrollPane(mainPanel);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        UiTheme.styleScroll(scrollPane);
        root.add(scrollPane, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        JButton close = UiTheme.button("关闭", false);
        close.addActionListener(event -> dispose());
        actions.add(close);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private void populateInvitations() {
        List<Org_info> invitations = model.getPendingTeamInvitations();
        Map<Integer, Group_info> groups = model.getGroups();
        if (invitations.isEmpty()) {
            showEmptyState();
        }
        for (Org_info invitation : invitations) {
            Group_info parent = groups.get(invitation.getGroup_id());
            String parentName = parent == null ? "未知群聊" : parent.get_Group_name();
            JPanel row = new JPanel(new BorderLayout());
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
            row.add(createInvitationPanel(invitation, parentName, row));
            row.setAlignmentX(LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
            mainPanel.add(row);
        }
    }

    private JPanel createInvitationPanel(Org_info invitation, String parentName, JPanel row) {
        JPanel panel = UiTheme.panel(new BorderLayout(10, 9), UiTheme.SURFACE_ALT);
        panel.setBorder(UiTheme.outline(12, 12, 10, 12));

        JPanel details = new JPanel(new GridLayout(2, 1, 0, 4));
        details.setOpaque(false);
        JLabel title = UiTheme.label(invitation.getOrg_name(), 16, Font.BOLD, UiTheme.TEXT);
        title.setToolTipText("小组 " + invitation.getOrg_name());
        details.add(title);

        String context = invitation.getFromUser() + " 邀请你加入此小组 · 所属群聊 " + parentName;
        JLabel description = UiTheme.label(context, 13, Font.PLAIN, UiTheme.MUTED);
        description.setToolTipText("邀请详情 " + context);
        details.add(description);
        panel.add(details, BorderLayout.CENTER);

        JButton accept = UiTheme.button("接受", true);
        JButton decline = UiTheme.button("拒绝", false);
        acceptButtons.add(accept);

        accept.addActionListener(event -> {
            controller.respondToTeamInvitation(invitation.getOrg_id(), true);
            disableAllAcceptButtons();
            accept.setText("已接受");
            decline.setVisible(false);
        });
        decline.addActionListener(event -> {
            controller.respondToTeamInvitation(invitation.getOrg_id(), false);
            acceptButtons.remove(accept);
            mainPanel.remove(row);
            if (mainPanel.getComponentCount() == 0) {
                showEmptyState();
            }
            mainPanel.revalidate();
            mainPanel.repaint();
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(decline);
        actions.add(accept);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private void showEmptyState() {
        JLabel empty = UiTheme.label("暂无待处理的小组邀请", 14, Font.PLAIN, UiTheme.MUTED);
        empty.setAlignmentX(LEFT_ALIGNMENT);
        empty.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
        mainPanel.add(empty);
    }

    private void disableAllAcceptButtons() {
        for (JButton button : acceptButtons) {
            button.setEnabled(false);
            button.setText("已禁用");
        }
    }
}
