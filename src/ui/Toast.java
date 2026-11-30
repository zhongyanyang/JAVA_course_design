package ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Lightweight non-blocking toast notification anchored near the bottom of the owner window.
 */
public final class Toast {
    public enum Kind {
        INFO,
        SUCCESS,
        ERROR
    }

    private Toast() {}

    public static void show(Component owner, String text, Kind kind) {
        if (text == null || text.isEmpty() || GraphicsEnvironment.isHeadless() || Boolean.getBoolean("chat.test.silent")) {
            return;
        }
        Runnable task = () -> display(owner, text, kind == null ? Kind.INFO : kind);
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private static void display(Component owner, String text, Kind kind) {
        Window anchor = owner instanceof Window ? (Window) owner : (owner == null ? null : SwingUtilities.getWindowAncestor(owner));
        JWindow toast = new JWindow(anchor);
        toast.setFocusableWindowState(false);

        Color bg;
        switch (kind) {
            case SUCCESS:
                bg = new Color(0x06, 0x5F, 0x46);
                break;
            case ERROR:
                bg = new Color(0x99, 0x1B, 0x1B);
                break;
            default:
                bg = new Color(0x1F, 0x29, 0x37);
                break;
        }

        RoundedPanel card = new RoundedPanel(18, bg, new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        JLabel label = new JLabel(text);
        label.setFont(AppTheme.uiFont(Font.PLAIN, 12.5f));
        label.setForeground(Color.WHITE);
        card.add(label, BorderLayout.CENTER);

        toast.setBackground(new Color(0, 0, 0, 0));
        toast.setContentPane(card);
        toast.pack();

        if (anchor != null && anchor.isShowing()) {
            Point loc = anchor.getLocationOnScreen();
            int x = loc.x + (anchor.getWidth() - toast.getWidth()) / 2;
            int y = loc.y + anchor.getHeight() - toast.getHeight() - 60;
            toast.setLocation(x, Math.max(loc.y + 20, y));
        } else {
            toast.setLocationRelativeTo(null);
        }

        toast.setVisible(true);
        Timer timer = new Timer(2500, e -> toast.dispose());
        timer.setRepeats(false);
        timer.start();
    }
}
