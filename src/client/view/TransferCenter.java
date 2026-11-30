package client.view;

import client.handler.FileMessageHandler;
import ui.AppTheme;
import ui.PillLabel;
import ui.RoundedPanel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * 统一的文件传输管理窗口：按队列展示所有发送/接收任务、实时速率与校验结果。
 */
public final class TransferCenter extends JFrame {
    private static TransferCenter instance;

    private final JPanel listPanel;
    private final PillLabel activeCountBadge;
    private final JLabel emptyLabel;
    private final List<TransferItemPanel> items = new ArrayList<>();
    private boolean positioned = false;

    private TransferCenter() {
        setTitle("文件传输");
        setSize(460, 540);
        setMinimumSize(new Dimension(380, 340));
        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setAutoRequestFocus(false);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(AppTheme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        // 顶部栏
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);

        JPanel titleGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleGroup.setOpaque(false);
        JLabel title = new JLabel("文件传输");
        title.setFont(AppTheme.uiFont(Font.BOLD, 16f));
        title.setForeground(AppTheme.TEXT);

        activeCountBadge = new PillLabel("进行中 0", AppTheme.ACCENT_SOFT, AppTheme.ACCENT);
        titleGroup.add(title);
        titleGroup.add(activeCountBadge);

        JButton clearDoneBtn = new JButton("清除已完成");
        AppTheme.ghost(clearDoneBtn);
        clearDoneBtn.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        clearDoneBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearDoneBtn.addActionListener(e -> clearCompleted());

        header.add(titleGroup, BorderLayout.WEST);
        header.add(clearDoneBtn, BorderLayout.EAST);

        // 主体列表
        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBackground(AppTheme.BG);

        emptyLabel = new JLabel("暂无传输任务", SwingConstants.CENTER);
        emptyLabel.setFont(AppTheme.uiFont(Font.PLAIN, 13.5f));
        emptyLabel.setForeground(AppTheme.TEXT_MUTED);
        emptyLabel.setBorder(BorderFactory.createEmptyBorder(60, 20, 60, 20));
        emptyLabel.setAlignmentX(CENTER_ALIGNMENT);
        listPanel.add(emptyLabel);

        JScrollPane scrollPane = new JScrollPane(listPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getViewport().setBackground(AppTheme.BG);

        root.add(header, BorderLayout.NORTH);
        root.add(scrollPane, BorderLayout.CENTER);
        setContentPane(root);
    }

    private static boolean isSilent() {
        return GraphicsEnvironment.isHeadless() || Boolean.getBoolean("chat.test.silent");
    }

    private static TransferCenter getOrCreate() {
        if (instance == null) {
            instance = new TransferCenter();
        }
        return instance;
    }

    public static void showCenter() {
        if (isSilent()) {
            return;
        }
        Runnable task = () -> {
            TransferCenter center = getOrCreate();
            if (!center.positioned) {
                center.positionBottomRight();
                center.positioned = true;
            }
            if (!center.isVisible()) {
                center.setVisible(true);
            }
            if ((center.getExtendedState() & ICONIFIED) != 0) {
                center.setExtendedState(NORMAL);
            }
            center.toFront();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    public static void resetSession() {
        if (isSilent()) {
            return;
        }
        Runnable task = () -> {
            if (instance == null) {
                return;
            }
            instance.items.clear();
            instance.listPanel.removeAll();
            instance.listPanel.add(instance.emptyLabel);
            instance.refreshSummary();
            instance.setVisible(false);
            instance.dispose();
            instance = null;
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    static TransferItemPanel addItem(String title, String fileName, Runnable cancelAction) {
        TransferCenter center = getOrCreate();
        TransferItemPanel item = new TransferItemPanel(center, title, fileName, cancelAction);
        center.items.add(0, item);
        center.rebuildList();
        return item;
    }

    private void positionBottomRight() {
        GraphicsConfiguration gc = getGraphicsConfiguration();
        Rectangle bounds = gc != null ? gc.getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        int x = bounds.x + bounds.width - insets.right - getWidth() - 20;
        int y = bounds.y + bounds.height - insets.bottom - getHeight() - 20;
        setLocation(Math.max(bounds.x + insets.left, x), Math.max(bounds.y + insets.top, y));
    }

    void removeItem(TransferItemPanel item) {
        items.remove(item);
        rebuildList();
    }

    private void clearCompleted() {
        items.removeIf(TransferItemPanel::isFinished);
        rebuildList();
    }

    private void rebuildList() {
        listPanel.removeAll();
        if (items.isEmpty()) {
            listPanel.add(emptyLabel);
        } else {
            for (int i = 0; i < items.size(); i++) {
                if (i > 0) {
                    listPanel.add(Box.createVerticalStrut(10));
                }
                listPanel.add(items.get(i));
            }
        }
        refreshSummary();
        listPanel.revalidate();
        listPanel.repaint();
    }

    void refreshSummary() {
        int active = 0;
        for (TransferItemPanel item : items) {
            if (!item.isFinished()) {
                active++;
            }
        }
        activeCountBadge.setText("进行中 " + active);
        if (active > 0) {
            activeCountBadge.setPillColors(AppTheme.ACCENT_SOFT, AppTheme.ACCENT);
        } else {
            activeCountBadge.setPillColors(new Color(0xF3, 0xF4, 0xF6), AppTheme.TEXT_MUTED);
        }
    }

    /**
     * 单个文件传输任务卡片。
     */
    static final class TransferItemPanel extends RoundedPanel {
        private final TransferCenter center;
        private final boolean isSend;
        private final String fileName;
        private final Runnable cancelAction;

        private final PillLabel statusBadge;
        private final JProgressBar progressBar;
        private final JLabel detailLabel;
        private final JButton actionButton;
        private final JButton saveButton;

        private String fileId;
        private boolean finished = false;
        private boolean cancelled = false;
        private boolean succeeded = false;

        private long lastSampleTimeMs = 0L;
        private long lastSampleBytes = 0L;
        private long lastUiUpdateMs = 0L;
        private double smoothedBps = -1.0;

        TransferItemPanel(TransferCenter center, String title, String fileName, Runnable cancelAction) {
            super(12, AppTheme.CARD, new BorderLayout(0, 8));
            this.center = center;
            this.isSend = title != null && title.contains("发送");
            this.fileName = fileName == null ? "未知文件" : fileName;
            this.cancelAction = cancelAction;

            setBorderColor(AppTheme.BORDER);
            setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
            setAlignmentX(LEFT_ALIGNMENT);

            // 顶行：方向徽章 + 文件名 + 状态徽章
            JPanel topRow = new JPanel(new BorderLayout(8, 0));
            topRow.setOpaque(false);

            PillLabel dirBadge = isSend
                ? new PillLabel("↑ 发送", AppTheme.ACCENT_SOFT, AppTheme.ACCENT)
                : new PillLabel("↓ 接收", AppTheme.SUCCESS_SOFT, new Color(0x06, 0x5F, 0x46));

            JLabel nameLabel = new JLabel(this.fileName);
            nameLabel.setFont(AppTheme.uiFont(Font.BOLD, 13.5f));
            nameLabel.setForeground(AppTheme.TEXT);
            nameLabel.setToolTipText(this.fileName);

            statusBadge = new PillLabel("传输中", AppTheme.ACCENT_SOFT, AppTheme.ACCENT);

            JPanel leftGroup = new JPanel(new BorderLayout(8, 0));
            leftGroup.setOpaque(false);
            leftGroup.add(dirBadge, BorderLayout.WEST);
            leftGroup.add(nameLabel, BorderLayout.CENTER);

            topRow.add(leftGroup, BorderLayout.CENTER);
            topRow.add(statusBadge, BorderLayout.EAST);

            // 中间：进度条 + 详情
            JPanel midPanel = new JPanel(new BorderLayout(0, 5));
            midPanel.setOpaque(false);

            progressBar = new JProgressBar(0, 100);
            progressBar.setStringPainted(false);
            progressBar.setPreferredSize(new Dimension(0, 8));
            progressBar.setForeground(AppTheme.ACCENT);

            detailLabel = new JLabel("准备传输...");
            detailLabel.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
            detailLabel.setForeground(AppTheme.TEXT_MUTED);

            midPanel.add(progressBar, BorderLayout.NORTH);
            midPanel.add(detailLabel, BorderLayout.SOUTH);

            // 底行：操作按钮
            JPanel bottomRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            bottomRow.setOpaque(false);

            saveButton = new JButton("保存");
            AppTheme.primary(saveButton);
            saveButton.setFont(AppTheme.uiFont(Font.BOLD, 12f));
            saveButton.setVisible(false);
            saveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            saveButton.addActionListener(e -> {
                if (fileId != null) {
                    FileMessageHandler.downloadFile(fileId, center);
                }
            });

            actionButton = new JButton("取消");
            AppTheme.ghost(actionButton);
            actionButton.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
            actionButton.setForeground(AppTheme.DANGER);
            actionButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            actionButton.addActionListener(e -> {
                if (!finished) {
                    cancelled = true;
                    actionButton.setEnabled(false);
                    statusBadge.setText("取消中...");
                    statusBadge.setPillColors(AppTheme.WARNING_SOFT, new Color(0x92, 0x40, 0x0E));
                    if (this.cancelAction != null) {
                        Thread worker = new Thread(this.cancelAction, "cancel-transfer");
                        worker.setDaemon(true);
                        worker.start();
                    }
                } else {
                    center.removeItem(this);
                }
            });

            bottomRow.add(saveButton);
            bottomRow.add(actionButton);

            add(topRow, BorderLayout.NORTH);
            add(midPanel, BorderLayout.CENTER);
            add(bottomRow, BorderLayout.SOUTH);
        }

        @Override
        public Dimension getMaximumSize() {
            Dimension pref = getPreferredSize();
            return new Dimension(Integer.MAX_VALUE, pref.height);
        }

        boolean isFinished() {
            return finished;
        }

        void attachFile(String fileId) {
            this.fileId = fileId;
            if (finished && succeeded && !isSend && fileId != null) {
                saveButton.setVisible(true);
                revalidate();
                repaint();
            }
        }

        void updateProgress(long bytes, long size) {
            if (finished) {
                return;
            }
            long now = System.currentTimeMillis();
            if (lastSampleTimeMs == 0L) {
                lastSampleTimeMs = now;
                lastSampleBytes = bytes;
            } else {
                long dt = now - lastSampleTimeMs;
                if (dt >= 200) {
                    long db = bytes - lastSampleBytes;
                    if (db >= 0) {
                        double instantBps = db * 1000.0 / dt;
                        smoothedBps = smoothedBps < 0 ? instantBps : (0.3 * instantBps + 0.7 * smoothedBps);
                    }
                    lastSampleTimeMs = now;
                    lastSampleBytes = bytes;
                }
            }

            if (now - lastUiUpdateMs < 100 && bytes < size) {
                return;
            }
            lastUiUpdateMs = now;

            int percent = size <= 0 ? 100 : (int) Math.min(100, Math.round(bytes * 100.0 / size));
            progressBar.setValue(percent);

            StringBuilder sb = new StringBuilder();
            sb.append(AppTheme.formatBytes(bytes))
              .append(" / ")
              .append(AppTheme.formatBytes(size))
              .append(" · ")
              .append(percent)
              .append("%");

            if (smoothedBps > 1.0) {
                sb.append(" · ").append(AppTheme.formatBytes((long) smoothedBps)).append("/s");
                if (size > bytes) {
                    long remSec = (long) Math.ceil((size - bytes) / smoothedBps);
                    sb.append(" · 剩余 ").append(AppTheme.formatDuration(remSec));
                }
            }
            detailLabel.setText(sb.toString());
        }

        void finishTransfer(String result, boolean success) {
            finished = true;
            succeeded = success;
            if (success) {
                progressBar.setValue(100);
                progressBar.setForeground(AppTheme.SUCCESS);
                statusBadge.setText("已完成");
                statusBadge.setPillColors(AppTheme.SUCCESS_SOFT, new Color(0x06, 0x5F, 0x46));
                detailLabel.setText(result == null || result.isEmpty() ? "传输完成" : result);
                if (!isSend && fileId != null) {
                    saveButton.setVisible(true);
                }
            } else if (cancelled) {
                progressBar.setForeground(AppTheme.WARNING);
                statusBadge.setText("已取消");
                statusBadge.setPillColors(AppTheme.WARNING_SOFT, new Color(0x92, 0x40, 0x0E));
                detailLabel.setText(result == null || result.isEmpty() ? "传输已取消" : result);
            } else {
                progressBar.setForeground(AppTheme.DANGER);
                statusBadge.setText("失败");
                statusBadge.setPillColors(AppTheme.DANGER_SOFT, AppTheme.DANGER);
                detailLabel.setText(result == null || result.isEmpty() ? "传输失败" : result);
            }

            actionButton.setText("移除");
            actionButton.setForeground(AppTheme.TEXT_MUTED);
            actionButton.setEnabled(true);
            center.refreshSummary();
            revalidate();
            repaint();
        }
    }
}
