package ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;

/**
 * Circular or rounded-square initial avatar with optional online status dot.
 */
public class Avatar extends JComponent {
    private String name;
    private int size;
    private Boolean online;
    private boolean roundedSquare;

    public Avatar(String name, int size) {
        this(name, size, false);
    }

    public Avatar(String name, int size, boolean roundedSquare) {
        this.name = name == null ? "" : name;
        this.size = size;
        this.roundedSquare = roundedSquare;
        setOpaque(false);
        Dimension d = new Dimension(size, size);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
    }

    public void setAvatarName(String name) {
        this.name = name == null ? "" : name;
        repaint();
    }

    public void setOnline(Boolean online) {
        this.online = online;
        repaint();
    }

    public void setRoundedSquare(boolean roundedSquare) {
        this.roundedSquare = roundedSquare;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Color bg = AppTheme.avatarColor(name);
            g2.setColor(bg);
            if (roundedSquare) {
                int arc = Math.max(8, Math.round(size * 0.28f));
                g2.fillRoundRect(0, 0, size, size, arc, arc);
            } else {
                g2.fillOval(0, 0, size, size);
            }

            if (!name.isEmpty()) {
                int cp = name.codePointAt(0);
                String initial = new String(Character.toChars(cp)).toUpperCase();
                Font font = AppTheme.uiFont(Font.BOLD, Math.max(11f, size * 0.42f));
                g2.setFont(font);
                g2.setColor(Color.WHITE);
                FontMetrics fm = g2.getFontMetrics();
                int x = (size - fm.stringWidth(initial)) / 2;
                int y = (size - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(initial, x, y);
            }

            if (online != null) {
                int dot = Math.max(8, Math.round(size * 0.28f));
                int dx = size - dot;
                int dy = size - dot;
                g2.setColor(Color.WHITE);
                g2.fillOval(dx - 2, dy - 2, dot + 4, dot + 4);
                g2.setColor(online ? AppTheme.SUCCESS : AppTheme.TEXT_MUTED);
                g2.fillOval(dx, dy, dot, dot);
            }
        } finally {
            g2.dispose();
        }
    }
}
