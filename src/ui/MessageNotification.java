package ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * 新消息桌面右下角提醒浮窗与节流提示音：不抢占当前输入焦点，点击可直接跳转到对应聊天窗口。
 */
public final class MessageNotification {
    private static final int MAX_STACK = 3;
    private static final int POPUP_WIDTH = 330;
    private static final int POPUP_HEIGHT = 88;
    private static final int GAP = 10;
    private static final long SOUND_THROTTLE_MS = 1500L;
    private static final int AUTO_DISMISS_MS = 4500;
    private static final int HOVER_EXIT_DISMISS_MS = 2000;

    private static volatile boolean popupEnabled = true;
    private static volatile boolean soundEnabled = true;
    private static long lastBeepTimeMs = 0L;

    // 仅在 Swing EDT 上读写
    private static final List<JWindow> ACTIVE_WINDOWS = new ArrayList<>();

    private MessageNotification() {}

    public static boolean isPopupEnabled() {
        return popupEnabled;
    }

    public static void setPopupEnabled(boolean enabled) {
        popupEnabled = enabled;
    }

    public static boolean isSoundEnabled() {
        return soundEnabled;
    }

    public static void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
    }

    public static boolean isSilent() {
        return GraphicsEnvironment.isHeadless() || Boolean.getBoolean("chat.test.silent");
    }

    public static synchronized void playSound() {
        if (isSilent() || !soundEnabled) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBeepTimeMs >= SOUND_THROTTLE_MS) {
            lastBeepTimeMs = now;
            try {
                Toolkit.getDefaultToolkit().beep();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void show(String title, String preview, String tag, String avatarName, Runnable onClick) {
        if (isSilent()) {
            return;
        }
        playSound();
        if (!popupEnabled) {
            return;
        }
        Runnable task = () -> displayPopup(title, preview, tag, avatarName, onClick);
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    /**
     * 供自动化测试或登出时清理所有通知浮窗。
     */
    public static void clearAll() {
        if (isSilent()) {
            return;
        }
        Runnable task = () -> {
            for (JWindow w : new ArrayList<>(ACTIVE_WINDOWS)) {
                w.dispose();
            }
            ACTIVE_WINDOWS.clear();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private static void displayPopup(String title, String preview, String tag, String avatarName, Runnable onClick) {
        while (ACTIVE_WINDOWS.size() >= MAX_STACK) {
            JWindow oldest = ACTIVE_WINDOWS.remove(0);
            oldest.dispose();
        }

        JWindow win = new JWindow();
        win.setFocusableWindowState(false);
        win.setAlwaysOnTop(true);
        win.setBackground(new Color(0, 0, 0, 0));
        win.setSize(POPUP_WIDTH, POPUP_HEIGHT);

        RoundedPanel card = new RoundedPanel(14, AppTheme.CARD, new BorderLayout(10, 0));
        card.setBorderColor(AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 12));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        boolean squareAvatar = "群聊".equals(tag) || "小组".equals(tag);
        Avatar avatar = new Avatar(avatarName, 40, squareAvatar);
        JPanel avatarWrap = new JPanel(new BorderLayout());
        avatarWrap.setOpaque(false);
        avatarWrap.add(avatar, BorderLayout.CENTER);

        JPanel rightCol = new JPanel(new BorderLayout(0, 6));
        rightCol.setOpaque(false);

        // 顶行：标题 + 标签 + 关闭按钮
        JPanel topRow = new JPanel(new BorderLayout(6, 0));
        topRow.setOpaque(false);

        JPanel titleAndTag = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        titleAndTag.setOpaque(false);

        String safeTitle = truncate(title == null ? "新消息" : title, 14);
        JLabel titleLbl = new JLabel(safeTitle);
        titleLbl.setFont(AppTheme.uiFont(Font.BOLD, 13.5f));
        titleLbl.setForeground(AppTheme.TEXT);

        Color tagBg = AppTheme.ACCENT_SOFT;
        Color tagFg = AppTheme.ACCENT;
        if ("群聊".equals(tag)) {
            tagBg = new Color(0xF3, 0xE8, 0xFF);
            tagFg = AppTheme.PURPLE;
        } else if ("小组".equals(tag)) {
            tagBg = AppTheme.WARNING_SOFT;
            tagFg = new Color(0x92, 0x40, 0x0E);
        }
        PillLabel tagPill = new PillLabel(tag == null ? "消息" : tag, tagBg, tagFg);
        tagPill.setFont(AppTheme.uiFont(Font.BOLD, 10.5f));

        titleAndTag.add(titleLbl);
        titleAndTag.add(tagPill);

        JButton closeBtn = new JButton("\u00d7");
        AppTheme.ghost(closeBtn);
        closeBtn.setFont(AppTheme.uiFont(Font.BOLD, 15f));
        closeBtn.setForeground(AppTheme.TEXT_MUTED);
        closeBtn.setBorder(BorderFactory.createEmptyBorder(0, 6, 2, 6));
        closeBtn.setFocusable(false);
        closeBtn.setContentAreaFilled(false);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        topRow.add(titleAndTag, BorderLayout.CENTER);
        topRow.add(closeBtn, BorderLayout.EAST);

        // 底行：消息摘要 + 点击查看提示
        JPanel bottomRow = new JPanel(new BorderLayout(6, 0));
        bottomRow.setOpaque(false);

        String safePreview = truncate(preview == null ? "" : preview, 22);
        JLabel previewLbl = new JLabel(safePreview);
        previewLbl.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
        previewLbl.setForeground(AppTheme.TEXT_MUTED);

        JLabel clickHint = new JLabel("点击查看");
        clickHint.setFont(AppTheme.uiFont(Font.PLAIN, 11f));
        clickHint.setForeground(AppTheme.ACCENT);

        bottomRow.add(previewLbl, BorderLayout.CENTER);
        bottomRow.add(clickHint, BorderLayout.EAST);

        rightCol.add(topRow, BorderLayout.NORTH);
        rightCol.add(bottomRow, BorderLayout.SOUTH);

        card.add(avatarWrap, BorderLayout.WEST);
        card.add(rightCol, BorderLayout.CENTER);
        win.setContentPane(card);

        Timer dismissTimer = new Timer(AUTO_DISMISS_MS, null);
        dismissTimer.setRepeats(false);

        Runnable closePopup = () -> {
            dismissTimer.stop();
            if (ACTIVE_WINDOWS.remove(win)) {
                win.dispose();
                layoutStack();
            } else if (win.isDisplayable()) {
                win.dispose();
            }
        };

        dismissTimer.addActionListener(e -> closePopup.run());
        closeBtn.addActionListener(e -> closePopup.run());

        MouseAdapter hoverAndClick = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBorderColor(AppTheme.ACCENT);
                dismissTimer.stop();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), card);
                if (!new Rectangle(0, 0, card.getWidth(), card.getHeight()).contains(p)) {
                    card.setBorderColor(AppTheme.BORDER);
                    dismissTimer.setInitialDelay(HOVER_EXIT_DISMISS_MS);
                    dismissTimer.restart();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    closePopup.run();
                    if (onClick != null) {
                        onClick.run();
                    }
                }
            }
        };

        attachMouseRecursive(card, closeBtn, hoverAndClick);

        ACTIVE_WINDOWS.add(win);
        layoutStack();
        win.setVisible(true);
        dismissTimer.start();
    }

    private static void attachMouseRecursive(Component comp, Component excluded, MouseAdapter listener) {
        if (comp == excluded) {
            return;
        }
        comp.addMouseListener(listener);
        if (comp instanceof Container) {
            for (Component child : ((Container) comp).getComponents()) {
                attachMouseRecursive(child, excluded, listener);
            }
        }
    }

    private static void layoutStack() {
        if (ACTIVE_WINDOWS.isEmpty()) {
            return;
        }
        GraphicsConfiguration gc = ACTIVE_WINDOWS.get(0).getGraphicsConfiguration();
        Rectangle bounds = gc != null ? gc.getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        int x = bounds.x + bounds.width - insets.right - POPUP_WIDTH - 18;
        int bottomBase = bounds.y + bounds.height - insets.bottom - 18;

        for (int i = 0; i < ACTIVE_WINDOWS.size(); i++) {
            JWindow w = ACTIVE_WINDOWS.get(i);
            int y = bottomBase - (i + 1) * POPUP_HEIGHT - i * GAP;
            w.setLocation(Math.max(bounds.x + insets.left, x), Math.max(bounds.y + insets.top, y));
        }
    }

    private static String truncate(String text, int maxChars) {
        if (text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, Math.max(1, maxChars - 1)) + "…";
    }
}
