package client.view;

import client.controller.VoiceCallController;
import info.Voice_info;
import info.Voice_info.CallStatus;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Objects;

public class VoiceCallView extends JFrame {
    private static final long serialVersionUID = 1L;

    private final VoiceCallController controller;
    private final String currentUsername;
    private Voice_info voiceInfo;
    private final JTextArea statusLabel = new JTextArea(2, 24);
    private final JLabel durationLabel = UiTheme.label(" ", 15, Font.BOLD, UiTheme.ACCENT);
    private final JButton acceptButton = UiTheme.button("接听", true);
    private final JButton rejectButton = UiTheme.button("拒绝", false);
    private Timer durationTimer;
    private long callStartTime;

    public VoiceCallView(VoiceCallController controller, Voice_info voiceInfo, String currentUsername) {
        this.controller = controller;
        this.voiceInfo = voiceInfo;
        this.currentUsername = currentUsername;

        setTitle(isInitiator() ? "呼出通话" : "来电");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setContentPane(createContent());
        setResizable(false);
        updateCallStatus(voiceInfo.getStatus());
        pack();
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                controller.endCall(VoiceCallView.this.voiceInfo.getCall_id());
            }

            @Override
            public void windowClosed(WindowEvent event) {
                stopDurationTimer();
            }
        });
    }

    private JPanel createContent() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setPreferredSize(new Dimension(440, 225));
        root.setBackground(UiTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JPanel call = new JPanel(new BorderLayout(12, 10));
        call.setBackground(UiTheme.SURFACE);
        call.setBorder(UiTheme.outline(16, 16, 16, 16));
        root.add(call, BorderLayout.CENTER);

        String peer = peerName();
        String title = voiceInfo.isIs_conference() ? "语音会议" : peer;
        JPanel person = new JPanel(new BorderLayout(12, 0));
        person.setOpaque(false);
        person.add(UiTheme.avatar(voiceInfo.isIs_conference() ? "会" : peer, 46), BorderLayout.WEST);
        JLabel name = UiTheme.label(title, 21, Font.BOLD, UiTheme.TEXT);
        name.setToolTipText("通话对象 " + title);
        person.add(name, BorderLayout.CENTER);
        person.add(durationLabel, BorderLayout.EAST);
        call.add(person, BorderLayout.NORTH);

        statusLabel.setFont(UiTheme.font(14, Font.PLAIN));
        statusLabel.setForeground(UiTheme.MUTED);
        statusLabel.setOpaque(false);
        statusLabel.setEditable(false);
        statusLabel.setLineWrap(true);
        statusLabel.setWrapStyleWord(true);
        statusLabel.setFocusable(false);
        statusLabel.getAccessibleContext().setAccessibleName("通话状态");
        call.add(statusLabel, BorderLayout.CENTER);

        acceptButton.addActionListener(event -> controller.acceptCall(voiceInfo.getCall_id()));
        rejectButton.setForeground(UiTheme.DANGER);
        rejectButton.addActionListener(event -> {
            if (voiceInfo.getStatus() == CallStatus.REQUESTING) {
                controller.rejectCall(voiceInfo.getCall_id());
            } else {
                controller.endCall(voiceInfo.getCall_id());
            }
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(acceptButton);
        actions.add(rejectButton);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private boolean isInitiator() {
        return Objects.equals(currentUsername, voiceInfo.getFrom_username());
    }

    private String peerName() {
        if (!isInitiator()) {
            return Objects.toString(voiceInfo.getFrom_username(), "语音通话");
        }
        List<String> participants = voiceInfo.getParticipants();
        return participants == null || participants.isEmpty() ? "语音通话" : participants.get(0);
    }

    public void updateCallStatus(CallStatus status) {
        voiceInfo.setStatus(status);
        if (status == null) {
            showCallError(voiceInfo);
            return;
        }

        switch (status) {
            case REQUESTING:
                setStatus(isInitiator() ? "等待对方接听…" : "邀请你进行语音通话", UiTheme.ACCENT);
                acceptButton.setVisible(!isInitiator());
                acceptButton.setEnabled(!isInitiator());
                rejectButton.setText(isInitiator() ? "取消呼叫" : "拒绝");
                rejectButton.setEnabled(true);
                break;
            case ACCEPTED:
            case CONNECTING:
                setStatus("正在连接…", UiTheme.ACCENT);
                showHangupButton();
                break;
            case CONNECTED:
                setStatus("通话中", UiTheme.SUCCESS);
                showHangupButton();
                startDurationTimer();
                break;
            case ENDED:
                showCallEnded();
                break;
            case REJECTED:
                showCallRejected();
                break;
            case ERROR:
                showCallError(voiceInfo);
                break;
        }
    }

    private void showHangupButton() {
        acceptButton.setVisible(false);
        rejectButton.setText("挂断");
        rejectButton.setEnabled(true);
    }

    private void showTerminalStatus(String message, Color color) {
        setStatus(message, color);
        stopDurationTimer();
        acceptButton.setEnabled(false);
        rejectButton.setEnabled(false);
    }

    private void setStatus(String message, Color color) {
        statusLabel.setForeground(color);
        statusLabel.setText(message);
    }

    public void startDurationTimer() {
        if (durationTimer != null) {
            return;
        }
        callStartTime = System.nanoTime();
        durationTimer = new Timer(1000, event -> updateDurationLabel());
        durationTimer.start();
        updateDurationLabel();
    }

    private void stopDurationTimer() {
        if (durationTimer != null) {
            durationTimer.stop();
            durationTimer = null;
        }
    }

    private void updateDurationLabel() {
        long seconds = (System.nanoTime() - callStartTime) / 1_000_000_000;
        long hours = seconds / 3600;
        long minutes = seconds / 60 % 60;
        String duration = hours > 0
                ? String.format("%02d:%02d:%02d", hours, minutes, seconds % 60)
                : String.format("%02d:%02d", minutes, seconds % 60);
        durationLabel.setText(duration);
        durationLabel.getAccessibleContext().setAccessibleName("通话时长 " + duration);
    }

    public void showCallRejected() {
        showTerminalStatus("通话已拒绝", UiTheme.DANGER);
    }

    public void showCallEnded() {
        showTerminalStatus("通话已结束", UiTheme.MUTED);
    }

    public void showCallError(Voice_info voiceInfo) {
        String reason = voiceInfo.getError_message();
        showTerminalStatus(reason == null || reason.isBlank() ? "通话出错" : "通话出错，" + reason, UiTheme.DANGER);
    }

    public Voice_info getVoiceInfo() {
        return voiceInfo;
    }

    public void setVoiceInfo(Voice_info voiceInfo) {
        this.voiceInfo = voiceInfo;
    }
}
