package client.view;

import client.controller.ChatController;
import client.model.ClientModel;
import info.Group_info;
import ui.AppTheme;
import ui.RoundedPanel;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ItemEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/**
 * 创建小组的对话框：使用统一主题卡片布局与现代控件样式。
 */
public class CreateTeamDialog extends JDialog {
    private final ChatController controller;
    private final ClientModel model;

    private JComboBox<Group_info> parentGroupComboBox;
    private JTextField teamNameField;
    private JList<String> memberList;
    private DefaultListModel<String> memberListModel;

    public CreateTeamDialog(JFrame parent, ChatController controller, ClientModel model) {
        super(parent, "创建小组", true);
        this.controller = controller;
        this.model = model;

        setSize(420, 480);
        setLocationRelativeTo(parent);
        setResizable(false);

        initComponents();
        populateParentGroupComboBox();
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(AppTheme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        RoundedPanel formCard = new RoundedPanel(12, AppTheme.CARD, new GridBagLayout());
        formCard.setBorderColor(AppTheme.BORDER);
        formCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 4, 6, 6);

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.WEST;
        JLabel groupLbl = new JLabel("所属群聊");
        groupLbl.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        groupLbl.setForeground(AppTheme.TEXT_BODY);
        formCard.add(groupLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        parentGroupComboBox = new JComboBox<>();
        parentGroupComboBox.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        parentGroupComboBox.setPreferredSize(new Dimension(0, 34));
        formCard.add(parentGroupComboBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        JLabel nameLbl = new JLabel("小组名称");
        nameLbl.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        nameLbl.setForeground(AppTheme.TEXT_BODY);
        formCard.add(nameLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        teamNameField = new JTextField();
        teamNameField.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        teamNameField.setPreferredSize(new Dimension(0, 34));
        AppTheme.placeholder(teamNameField, "请输入小组名称");
        formCard.add(teamNameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        JLabel memberLbl = new JLabel("选择成员");
        memberLbl.setFont(AppTheme.uiFont(Font.BOLD, 12.5f));
        memberLbl.setForeground(AppTheme.TEXT_BODY);
        formCard.add(memberLbl, gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        gbc.weightx = 1;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.BOTH;
        memberListModel = new DefaultListModel<>();
        memberList = new JList<>(memberListModel);
        memberList.setFont(AppTheme.uiFont(Font.PLAIN, 13f));
        memberList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        JScrollPane listScroll = new JScrollPane(memberList);
        listScroll.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        formCard.add(listScroll, gbc);

        parentGroupComboBox.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                updateMemberList();
            }
        });

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonPanel.setOpaque(false);

        JButton cancelButton = new JButton("取消");
        AppTheme.secondary(cancelButton);
        cancelButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cancelButton.addActionListener(e -> dispose());

        JButton okButton = new JButton("创建小组");
        AppTheme.primary(okButton);
        okButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        okButton.addActionListener(e -> createTeam());

        buttonPanel.add(cancelButton);
        buttonPanel.add(okButton);

        root.add(formCard, BorderLayout.CENTER);
        root.add(buttonPanel, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private void populateParentGroupComboBox() {
        parentGroupComboBox.removeAllItems();
        Map<Integer, Group_info> groups = model.getGroups();
        for (Group_info groupInfo : groups.values()) {
            parentGroupComboBox.addItem(groupInfo);
        }
        updateMemberList();
    }

    private void updateMemberList() {
        memberListModel.clear();
        Group_info selectedGroup = (Group_info) parentGroupComboBox.getSelectedItem();
        if (selectedGroup != null) {
            ArrayList<String> members = new ArrayList<>(selectedGroup.getMembers());
            Collections.sort(members);
            for (String member : members) {
                memberListModel.addElement(member);
            }
        }
    }

    private void createTeam() {
        Group_info selectedGroup = (Group_info) parentGroupComboBox.getSelectedItem();
        if (selectedGroup == null) {
            JOptionPane.showMessageDialog(this, "请选择一个所属群聊。", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String teamName = teamNameField.getText().trim();
        if (teamName.isEmpty()) {
            JOptionPane.showMessageDialog(this, "小组名称不能为空。", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        List<String> selectedMembers = memberList.getSelectedValuesList();
        if (selectedMembers.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请至少选择一名小组成员。", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (!selectedMembers.contains(model.getCurrentUser())) {
            List<String> mutableMembers = new ArrayList<>(selectedMembers);
            mutableMembers.add(model.getCurrentUser());
            selectedMembers = mutableMembers;
        }

        int parentGroupId = selectedGroup.get_Group_id();
        controller.createTeam(parentGroupId, teamName, selectedMembers);
        dispose();
    }
}
