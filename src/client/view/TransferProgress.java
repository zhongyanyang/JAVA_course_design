package client.view;

import java.awt.*;
import javax.swing.*;

/** Functional transfer dialog; does not change existing chat layouts or styling. */
public final class TransferProgress {
    private JDialog dialog;
    private JProgressBar bar;
    private JLabel label;
    private JButton close;
    private volatile boolean cancelled;
    private volatile boolean finished;
    public TransferProgress(String title, String name, Runnable cancel) {
        if (GraphicsEnvironment.isHeadless() || Boolean.getBoolean("chat.test.silent")) return;
        SwingUtilities.invokeLater(() -> {
            dialog = new JDialog((Frame)null, title, false);
            bar = new JProgressBar(0,100); bar.setStringPainted(true);
            label = new JLabel(name);
            close = new JButton("取消");
            close.addActionListener(e -> {
                if (!finished) { cancelled = true; close.setEnabled(false); Thread worker=new Thread(cancel,"cancel-transfer"); worker.setDaemon(true); worker.start(); }
                else dialog.dispose();
            });
            dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override public void windowClosing(java.awt.event.WindowEvent e) { close.doClick(); }
            });
            JPanel panel = new JPanel(new BorderLayout(8,8));
            panel.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
            panel.add(label,BorderLayout.NORTH); panel.add(bar,BorderLayout.CENTER); panel.add(close,BorderLayout.SOUTH);
            dialog.setContentPane(panel); dialog.setSize(420,150); dialog.setLocationRelativeTo(null); dialog.setVisible(true);
        });
    }
    public boolean isCancelled() { return cancelled; }
    public void update(long bytes, long size) {
        SwingUtilities.invokeLater(() -> {
            if (bar == null || finished) return;
            bar.setValue(size == 0 ? 100 : (int)Math.min(100, bytes * 100.0 / size));
            bar.setString(bytes + " / " + size + " 字节（接收确认）");
        });
    }
    public void finish(String result, boolean success) {
        SwingUtilities.invokeLater(() -> {
            finished = true;
            if (label == null) return;
            label.setText(result); if (success) bar.setValue(100);
            close.setText("关闭"); close.setEnabled(true);
        });
    }
}
