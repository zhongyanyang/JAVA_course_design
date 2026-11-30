package ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.swing.JButton;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

/**
 * Shared modern light theme, color palette, typography, and FlatLaf helpers.
 */
public final class AppTheme {
    private static boolean installed = false;
    private static volatile String cachedFontFamily;
    private static volatile String cachedMonoFamily;

    public static final Color ACCENT = new Color(0x25, 0x63, 0xEB);
    public static final Color ACCENT_HOVER = new Color(0x1D, 0x4E, 0xD8);
    public static final Color ACCENT_PRESSED = new Color(0x1E, 0x40, 0xAF);
    public static final Color ACCENT_SOFT = new Color(0xEF, 0xF6, 0xFF);
    public static final Color BG = new Color(0xF5, 0xF7, 0xFA);
    public static final Color CARD = Color.WHITE;
    public static final Color BORDER = new Color(0xE5, 0xE7, 0xEB);
    public static final Color TEXT = new Color(0x11, 0x18, 0x27);
    public static final Color TEXT_BODY = new Color(0x1F, 0x29, 0x37);
    public static final Color TEXT_MUTED = new Color(0x6B, 0x72, 0x80);
    public static final Color SUCCESS = new Color(0x10, 0xB9, 0x81);
    public static final Color SUCCESS_SOFT = new Color(0xEC, 0xFD, 0xF5);
    public static final Color WARNING = new Color(0xF5, 0x9E, 0x0B);
    public static final Color WARNING_SOFT = new Color(0xFF, 0xFB, 0xEB);
    public static final Color DANGER = new Color(0xEF, 0x44, 0x44);
    public static final Color DANGER_SOFT = new Color(0xFE, 0xF2, 0xF2);
    public static final Color PURPLE = new Color(0x7C, 0x3A, 0xED);
    public static final Color BUBBLE_SELF = new Color(0xDB, 0xEA, 0xFE);
    public static final Color BUBBLE_OTHER = Color.WHITE;

    private static final Color[] AVATAR_PALETTE = {
        new Color(0x25, 0x63, 0xEB),
        new Color(0x0D, 0x94, 0x88),
        new Color(0x7C, 0x3A, 0xED),
        new Color(0xDB, 0x27, 0x77),
        new Color(0xEA, 0x58, 0x0C),
        new Color(0x02, 0x84, 0xC7),
        new Color(0x16, 0xA3, 0x4A),
        new Color(0x4F, 0x46, 0xE5)
    };

    private AppTheme() {}

    public static synchronized void install() {
        if (installed) {
            return;
        }
        try {
            installFlat();
            installed = true;
        } catch (Throwable t) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                installed = true;
            } catch (Exception ignored) {
            }
        }
    }

    private static void installFlat() {
        FlatLaf.setGlobalExtraDefaults(Map.of("@accentColor", "#2563EB"));
        FlatLightLaf.setup();
        UIManager.put("defaultFont", uiFont(Font.PLAIN, 13f));
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("ProgressBar.arc", 999);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("List.selectionBackground", ACCENT_SOFT);
        UIManager.put("List.selectionForeground", TEXT);
    }

    public static boolean isFlatLafActive() {
        try {
            return UIManager.getLookAndFeel() instanceof FlatLaf;
        } catch (Throwable t) {
            return false;
        }
    }

    public static Font uiFont(int style, float size) {
        String family = cachedFontFamily;
        if (family == null) {
            family = resolveFamily(
                "Microsoft YaHei UI",
                "Microsoft YaHei",
                "\u5fae\u8f6f\u96c5\u9ed1",
                "PingFang SC",
                "Noto Sans CJK SC"
            );
            if (family == null) {
                family = Font.DIALOG;
            }
            cachedFontFamily = family;
        }
        return new Font(family, style, Math.round(size)).deriveFont(size);
    }

    public static Font monoFont(int style, float size) {
        String family = cachedMonoFamily;
        if (family == null) {
            family = resolveFamily("Consolas", "JetBrains Mono", "Cascadia Mono");
            if (family == null) {
                family = Font.MONOSPACED;
            }
            cachedMonoFamily = family;
        }
        return new Font(family, style, Math.round(size)).deriveFont(size);
    }

    private static String resolveFamily(String... candidates) {
        try {
            String[] names = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            Set<String> available = new HashSet<>(Arrays.asList(names));
            for (String candidate : candidates) {
                if (available.contains(candidate)) {
                    return candidate;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static Color avatarColor(String name) {
        if (name == null || name.isEmpty()) {
            return AVATAR_PALETTE[0];
        }
        return AVATAR_PALETTE[Math.floorMod(name.hashCode(), AVATAR_PALETTE.length)];
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0) {
            bytes = 0;
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format("%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format("%.1f MB", mb);
        }
        double gb = mb / 1024.0;
        return String.format("%.1f GB", gb);
    }

    public static String formatDuration(long seconds) {
        if (seconds < 0) {
            seconds = 0;
        }
        if (seconds < 60) {
            return seconds + " \u79d2";
        }
        long minutes = seconds / 60;
        long rem = seconds % 60;
        if (minutes < 60) {
            return minutes + " \u5206 " + rem + " \u79d2";
        }
        long hours = minutes / 60;
        long remMin = minutes % 60;
        return hours + " \u5c0f\u65f6 " + remMin + " \u5206";
    }

    public static void primary(JButton button) {
        button.setFont(uiFont(Font.BOLD, 13f));
        button.setForeground(Color.WHITE);
        button.setBackground(ACCENT);
        button.putClientProperty(FlatClientProperties.STYLE,
            "background:#2563EB; foreground:#FFFFFF; hoverBackground:#1D4ED8; " +
            "pressedBackground:#1E40AF; borderWidth:0; focusWidth:0; arc:10; font:bold");
    }

    public static void secondary(JButton button) {
        button.setFont(uiFont(Font.PLAIN, 13f));
        button.setForeground(TEXT);
        button.putClientProperty(FlatClientProperties.STYLE,
            "background:#FFFFFF; foreground:#111827; borderColor:#E5E7EB; " +
            "hoverBackground:#F3F4F6; arc:10");
    }

    public static void ghost(JButton button) {
        button.setFont(uiFont(Font.PLAIN, 13f));
        button.setForeground(TEXT_BODY);
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
    }

    public static void danger(JButton button) {
        button.setFont(uiFont(Font.BOLD, 13f));
        button.setForeground(DANGER);
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        button.putClientProperty(FlatClientProperties.STYLE,
            "foreground:#EF4444; hoverBackground:#FEF2F2; pressedBackground:#FEE2E2; arc:10");
    }

    public static void placeholder(JTextComponent field, String text) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, text);
    }
}
