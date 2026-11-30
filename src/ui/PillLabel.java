package ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JLabel;

/**
 * Compact pill badge label for counts and status indicators.
 */
public class PillLabel extends JLabel {
    private Color pillBackground;

    public PillLabel(String text, Color bg, Color fg) {
        super(text, CENTER);
        this.pillBackground = bg;
        setOpaque(false);
        setForeground(fg);
        setFont(AppTheme.uiFont(Font.BOLD, 11.5f));
        setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
    }

    public void setPillColors(Color bg, Color fg) {
        this.pillBackground = bg;
        setForeground(fg);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (pillBackground != null && getText() != null && !getText().isEmpty()) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(pillBackground);
                int arc = getHeight();
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            } finally {
                g2.dispose();
            }
        }
        super.paintComponent(g);
    }
}
