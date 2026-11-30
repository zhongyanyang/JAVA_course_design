package client.view;

import client.controller.ChatController;
import client.model.ClientModel;
import info.Group_info;

import javax.swing.*;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CreateTeamDialog extends JDialog {
    private final ChatController controller;
    private final ClientModel model;
    private final JComboBox<Group_info> parentGroupComboBox = new JComboBox<>();
    private final JTextField teamNameField = new JTextField();
    private final DefaultListModel<String> memberListModel = new DefaultListModel<>();
    private final JList<String> memberList = new JList<>(memberListModel);

    public CreateTeamDialog(JFrame parent, ChatController controller, ClientModel model) {
        super(parent, "创建小组", true);
        this.controller = controller;
        this.model = model;

        setContentPane(createContent());
        for (Group_info group : model.getGroups().values()) {
            parentGroupComboBox.addItem(group);
        }
        updateMemberList();
        setMinimumSize(new Dimension(380, 390));
        setSize(455, 505);
        setLocationRelativeTo(parent);
    }

    private JPanel createContent() {
        JPanel root = UiTheme.panel(new BorderLayout(0, 14), UiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        root.add(UiTheme.label("创建小组", 23, Font.BOLD, UiTheme.TEXT), BorderLayout.NORTH);

        JPanel fields = UiTheme.panel(new GridLayout(2, 1, 0, 10), UiTheme.SURFACE);
        parentGroupComboBox.setFont(UiTheme.font(14, Font.PLAIN));
        parentGroupComboBox.setForeground(UiTheme.TEXT);
        parentGroupComboBox.setBackground(UiTheme.SURFACE_ALT);
        parentGroupComboBox.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                return new BasicArrowButton(SwingConstants.SOUTH, UiTheme.SURFACE_ALT,
                        UiTheme.BORDER, UiTheme.MUTED, UiTheme.SURFACE_ALT);
            }
        });
        DefaultListCellRenderer groupRenderer = new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setBackground(selected ? UiTheme.BORDER : UiTheme.SURFACE_ALT);
                setForeground(UiTheme.TEXT);
                return this;
            }
        };
        groupRenderer.putClientProperty("html.disable", true);
        parentGroupComboBox.setRenderer(groupRenderer);
        parentGroupComboBox.addItemListener(event -> {
            if (event.getStateChange() == ItemEvent.SELECTED) {
                updateMemberList();
            }
        });
        UiTheme.styleInput(teamNameField);
        fields.add(createField("所属群聊", parentGroupComboBox));
        fields.add(createField("小组名称", teamNameField));

        JPanel members = UiTheme.panel(new BorderLayout(0, 6), UiTheme.SURFACE);
        JLabel memberLabel = UiTheme.label("选择成员", 13, Font.BOLD, UiTheme.MUTED);
        memberLabel.setLabelFor(memberList);
        members.add(memberLabel, BorderLayout.NORTH);
        memberList.setFont(UiTheme.font(14, Font.PLAIN));
        memberList.setFixedCellHeight(29);
        memberList.setBackground(UiTheme.BACKGROUND);
        memberList.setForeground(UiTheme.TEXT);
        memberList.setSelectionBackground(UiTheme.BORDER);
        memberList.setSelectionForeground(UiTheme.ACCENT);
        memberList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        DefaultListCellRenderer memberRenderer = new DefaultListCellRenderer();
        memberRenderer.putClientProperty("html.disable", true);
        memberList.setCellRenderer(memberRenderer);
        JScrollPane memberScroll = new JScrollPane(memberList);
        UiTheme.styleScroll(memberScroll);
        members.add(memberScroll, BorderLayout.CENTER);
        members.add(UiTheme.label("按住 Ctrl 或 Shift 可多选", 12, Font.PLAIN, UiTheme.MUTED), BorderLayout.SOUTH);

        JPanel form = UiTheme.panel(new BorderLayout(0, 14), UiTheme.SURFACE);
        form.setBorder(UiTheme.outline(13, 14, 13, 14));
        form.add(fields, BorderLayout.NORTH);
        form.add(members, BorderLayout.CENTER);
        root.add(form, BorderLayout.CENTER);

        JButton cancel = UiTheme.button("取消", false);
        JButton create = UiTheme.button("创建小组", true);
        cancel.addActionListener(event -> dispose());
        create.addActionListener(event -> createTeam());
        getRootPane().setDefaultButton(create);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(create);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private JPanel createField(String title, JComponent input) {
        JPanel field = new JPanel(new BorderLayout(0, 5));
        field.setOpaque(false);
        JLabel label = UiTheme.label(title, 13, Font.BOLD, UiTheme.MUTED);
        label.setLabelFor(input);
        field.add(label, BorderLayout.NORTH);
        field.add(input, BorderLayout.CENTER);
        return field;
    }

    private void updateMemberList() {
        memberListModel.clear();
        Group_info group = (Group_info) parentGroupComboBox.getSelectedItem();
        if (group != null) {
            List<String> members = new ArrayList<>(group.getMembers());
            Collections.sort(members);
            for (String member : members) {
                memberListModel.addElement(member);
            }
        }
    }

    private void createTeam() {
        Group_info group = (Group_info) parentGroupComboBox.getSelectedItem();
        if (group == null) {
            JOptionPane.showMessageDialog(this, "请选择一个所属群聊。", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String name = teamNameField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "小组名称不能为空。", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        List<String> members = new ArrayList<>(memberList.getSelectedValuesList());
        if (members.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请至少选择一名小组成员。", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!members.contains(model.getCurrentUser())) {
            members.add(model.getCurrentUser());
        }

        controller.createTeam(group.get_Group_id(), name, members);
        dispose();
    }
}
