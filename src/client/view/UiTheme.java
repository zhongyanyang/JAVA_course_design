package client.view;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.text.JTextComponent;

/** Shared styling for the Swing client and server windows. */
public final class UiTheme {
    public static final Color BACKGROUND = new Color(0xF2F2F2);
    public static final Color SURFACE = new Color(0xFFFFFF);
    public static final Color SURFACE_ALT = new Color(0xE7E7E7);
    public static final Color BORDER = new Color(0xDFE3E8);
    public static final Color TEXT = new Color(0x20242A);
    public static final Color MUTED = new Color(0x5D6570);
    public static final Color ACCENT = new Color(0x0069B5);
    public static final Color ON_ACCENT = Color.WHITE;
    public static final Color SUCCESS = new Color(0x237047);
    public static final Color DANGER = new Color(0xA43D45);
    private static final Color SCROLL_THUMB = new Color(0xB8BEC6);
    private static final Color[] AVATAR_COLORS = {
        new Color(0xD9ECFA), new Color(0xDFEAFC), new Color(0xD9EBF2),
        new Color(0xF1E1EE), new Color(0xEAE5F6)
    };
    private static final String FONT_FAMILY = chooseFont();

    private UiTheme() {}

    private static String chooseFont() {
        for (String family : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            if (family.equals("Microsoft YaHei UI")) return family;
        }
        return Font.SANS_SERIF;
    }

    public static Font font(int size, int style) {
        return new Font(FONT_FAMILY, style, size);
    }

    public static JLabel label(String text, int size, int style, Color color) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", true);
        label.setFont(font(size, style));
        label.setForeground(color);
        return label;
    }

    public static JButton button(String text, boolean primary) {
        JButton button = new ThemeButton(text, primary);
        button.setFont(font(13, Font.BOLD));
        button.setForeground(primary ? ON_ACCENT : TEXT);
        button.setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setRolloverEnabled(true);
        return button;
    }

    public static Border outline(int top, int left, int bottom, int right) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(top, left, bottom, right));
    }

    public static void styleInput(JTextComponent input) {
        input.setFont(font(14, Font.PLAIN));
        input.setBackground(BACKGROUND);
        input.setForeground(TEXT);
        input.setCaretColor(ACCENT);
        input.setSelectionColor(BORDER);
        input.setSelectedTextColor(TEXT);
        input.setBorder(outline(9, 12, 9, 12));
    }

    public static void styleScroll(JScrollPane pane) {
        pane.setBorder(BorderFactory.createLineBorder(BORDER));
        pane.getViewport().setBackground(SURFACE);
        pane.setBackground(SURFACE);
        pane.getVerticalScrollBar().setUnitIncrement(16);
        pane.getVerticalScrollBar().setUI(new ThemeScrollBar());
        pane.getHorizontalScrollBar().setUI(new ThemeScrollBar());
    }

    static JPanel panel(LayoutManager layout, Color color) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(color);
        return panel;
    }

    static JLabel avatar(String name, int size) {
        String initial = name == null || name.isBlank() ? "?" : new String(Character.toChars(name.codePointAt(0)));
        Color fill = AVATAR_COLORS[Math.floorMod(name == null ? 0 : name.hashCode(), AVATAR_COLORS.length)];
        JLabel avatar = new JLabel(initial.toUpperCase(java.util.Locale.ROOT), SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(fill);
                int diameter = Math.min(getWidth(), getHeight());
                g.fillOval((getWidth() - diameter) / 2, (getHeight() - diameter) / 2, diameter, diameter);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        avatar.setFont(font(Math.max(12, size * 2 / 5), Font.BOLD));
        avatar.setForeground(TEXT);
        avatar.setPreferredSize(new Dimension(size, size));
        return avatar;
    }

    private static final class ThemeButton extends JButton {
        private final boolean primary;

        ThemeButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = primary && isEnabled() ? ACCENT : SURFACE_ALT;
            if (isEnabled() && (getModel().isPressed() || getModel().isRollover())) {
                fill = primary ? ACCENT.darker() : BORDER;
            }
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.setColor(isFocusOwner() ? (primary ? ON_ACCENT : ACCENT) : fill);
            g.drawRoundRect(1, 1, getWidth()-3, getHeight()-3, 11, 11);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private static final class ThemeScrollBar extends BasicScrollBarUI {
        @Override protected void configureScrollBarColors() {
            scrollBarWidth = 12;
        }

        @Override protected JButton createDecreaseButton(int orientation) { return hiddenButton(); }
        @Override protected JButton createIncreaseButton(int orientation) { return hiddenButton(); }

        private JButton hiddenButton() {
            JButton button = new JButton();
            Dimension size = new Dimension(0, 0);
            button.setPreferredSize(size);
            button.setMinimumSize(size);
            button.setMaximumSize(size);
            button.setFocusable(false);
            return button;
        }

        @Override protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
            graphics.setColor(BACKGROUND);
            graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
            if (bounds.isEmpty() || !component.isEnabled()) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isThumbRollover() ? MUTED : SCROLL_THUMB);
            g.fillRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 6, 6);
            g.dispose();
        }
    }
}
