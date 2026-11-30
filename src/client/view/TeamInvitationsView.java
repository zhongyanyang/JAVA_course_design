package client.view;

import client.controller.ChatController;
import client.model.ClientModel;
import info.Group_info;
import info.Org_info;
import ui.AppTheme;
import ui.RoundedPanel;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;

/**
 * 显示和处理小组邀请的窗口：统一圆角卡片风格。
 */
public class TeamInvitationsView extends JDialog {
    private final ChatController controller;
    private final ClientModel model;
    private JPanel mainPanel;
    private final List<JButton> acceptButtons = new ArrayList<>();

    public TeamInvitationsView(JFrame parent, ChatController controller, ClientModel model) {
        super(parent, "待处理的小组邀请", true);
        this.controller = controller;
        this.model = model;

        setSize(500, 420);
        setLocationRelativeTo(parent);

        initComponents();
        populateInvitations();
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(AppTheme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBackground(AppTheme.BG);

        JScrollPane scrollPane = new JScrollPane(mainPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getViewport().setBackground(AppTheme.BG);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottomPanel.setOpaque(false);
        JButton closeButton = new JButton("关闭");
        AppTheme.secondary(closeButton);
        closeButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeButton.addActionListener(e -> dispose());
        bottomPanel.add(closeButton);

        root.add(scrollPane, BorderLayout.CENTER);
        root.add(bottomPanel, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private void populateInvitations() {
        mainPanel.removeAll();
        acceptButtons.clear();
        List<Org_info> invitations = model.getPendingTeamInvitations();
        Map<Integer, Group_info> groups = model.getGroups();

        if (invitations.isEmpty()) {
            JLabel empty = new JLabel("没有待处理的邀请。", SwingConstants.CENTER);
            empty.setFont(AppTheme.uiFont(Font.PLAIN, 13.5f));
            empty.setForeground(AppTheme.TEXT_MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(40, 10, 40, 10));
            empty.setAlignmentX(CENTER_ALIGNMENT);
            mainPanel.add(empty);
        } else {
            for (Org_info invitation : invitations) {
                Group_info parentGroup = groups.get(invitation.getGroup_id());
                String parentGroupName = parentGroup != null ? parentGroup.get_Group_name() : "未知群聊";

                mainPanel.add(createInvitationPanel(invitation, parentGroupName));
                mainPanel.add(Box.createRigidArea(new Dimension(0, 8)));
            }
        }
        mainPanel.revalidate();
        mainPanel.repaint();
    }

    private JPanel createInvitationPanel(Org_info invitation, String parentGroupName) {
        RoundedPanel panel = new RoundedPanel(12, AppTheme.CARD, new BorderLayout(10, 8));
        panel.setBorderColor(AppTheme.BORDER);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        String text = String.format("<html><b>%s</b> 邀请您加入小组 <b>%s</b>（属于群聊: %s）</html>",
            invitation.getFromUser(), invitation.getOrg_name(), parentGroupName);
        JLabel label = new JLabel(text);
        label.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        label.setForeground(AppTheme.TEXT);
        panel.add(label, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonPanel.setOpaque(false);
        JButton acceptButton = new JButton("接受");
        AppTheme.primary(acceptButton);
        acceptButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JButton declineButton = new JButton("拒绝");
        AppTheme.secondary(declineButton);
        declineButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        acceptButtons.add(acceptButton);

        acceptButton.addActionListener(e -> {
            controller.respondToTeamInvitation(invitation.getOrg_id(), true);
            disableAllAcceptButtons();
            acceptButton.setText("已接受");
            acceptButton.setEnabled(false);
            declineButton.setVisible(false);
        });

        declineButton.addActionListener(e -> {
            controller.respondToTeamInvitation(invitation.getOrg_id(), false);
            panel.setVisible(false);
        });

        buttonPanel.add(acceptButton);
        buttonPanel.add(declineButton);
        panel.add(buttonPanel, BorderLayout.SOUTH);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height + 10));

        return panel;
    }

    private void disableAllAcceptButtons() {
        for (JButton button : acceptButtons) {
            button.setEnabled(false);
            button.setText("已禁用");
        }
    }
}
