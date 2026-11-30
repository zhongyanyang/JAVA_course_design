package client.view.chat;

import client.handler.FileMessageHandler;
import ui.AppTheme;
import ui.Avatar;
import ui.PillLabel;
import ui.RoundedPanel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.View;

/**
 * 现代聊天气泡消息流面板：支持自适应宽度文本气泡、内联图片卡片、文件保存卡片与系统通知。
 */
public class MessageListPanel extends JPanel implements Scrollable {
    private static final int MAX_THUMB_SIDE = 260;

    private final List<BubbleText> textBubbles = new ArrayList<>();
    private int maxBubbleWidth = 360;
    private JScrollPane hostScrollPane;

    public MessageListPanel() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(AppTheme.BG);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
    }

    public void attachScrollPane(JScrollPane scrollPane) {
        this.hostScrollPane = scrollPane;
        scrollPane.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int vw = scrollPane.getViewport().getWidth();
                if (vw > 0) {
                    updateMaxBubbleWidth(Math.max(200, (int) (vw * 0.62)));
                }
            }
        });
    }

    private void updateMaxBubbleWidth(int width) {
        if (Math.abs(this.maxBubbleWidth - width) < 4) {
            return;
        }
        this.maxBubbleWidth = width;
        for (BubbleText bubble : textBubbles) {
            bubble.setMaxWidth(width);
        }
        revalidate();
        repaint();
    }

    public void clearAll() {
        textBubbles.clear();
        removeAll();
        revalidate();
        repaint();
    }

    public void addSystemNotice(String text) {
        JPanel row = new MessageRow();
        row.setLayout(new FlowLayout(FlowLayout.CENTER, 0, 4));
        row.setOpaque(false);

        PillLabel pill = new PillLabel(text, new Color(0xE5, 0xE7, 0xEB), AppTheme.TEXT_MUTED);
        pill.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        row.add(pill);

        add(row);
        add(Box.createVerticalStrut(6));
        refreshAndScroll(true);
    }

    public void addChatBubble(String sender, String rawText, String timestamp, boolean isSelf,
                              boolean showSenderName, Component dialogOwner) {
        MessageContent content = MessageContent.parse(rawText);

        JPanel row = new MessageRow();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));

        Avatar avatar = new Avatar(sender, 32);
        avatar.setAlignmentY(TOP_ALIGNMENT);

        JPanel column = new JPanel() {
            @Override
            public Dimension getMaximumSize() {
                return getPreferredSize();
            }
        };
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setOpaque(false);
        column.setAlignmentY(TOP_ALIGNMENT);

        if (!isSelf && showSenderName && sender != null && !sender.isEmpty()) {
            JLabel nameLabel = new JLabel(sender);
            nameLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
            nameLabel.setForeground(AppTheme.TEXT_MUTED);
            nameLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 3, 4));
            nameLabel.setAlignmentX(LEFT_ALIGNMENT);
            column.add(nameLabel);
        }

        JComponent bubble = buildContentBubble(content, isSelf, dialogOwner);
        bubble.setAlignmentX(isSelf ? RIGHT_ALIGNMENT : LEFT_ALIGNMENT);
        column.add(bubble);

        if (timestamp != null && !timestamp.isEmpty()) {
            JLabel timeLabel = new JLabel(timestamp);
            timeLabel.setFont(AppTheme.uiFont(Font.PLAIN, 10.5f));
            timeLabel.setForeground(AppTheme.TEXT_MUTED);
            timeLabel.setBorder(BorderFactory.createEmptyBorder(3, 4, 0, 4));
            timeLabel.setAlignmentX(isSelf ? RIGHT_ALIGNMENT : LEFT_ALIGNMENT);
            column.add(timeLabel);
        }

        if (isSelf) {
            row.add(Box.createHorizontalGlue());
            row.add(column);
            row.add(Box.createHorizontalStrut(8));
            row.add(avatar);
        } else {
            row.add(avatar);
            row.add(Box.createHorizontalStrut(8));
            row.add(column);
            row.add(Box.createHorizontalGlue());
        }

        add(row);
        add(Box.createVerticalStrut(6));
        refreshAndScroll(true);
    }

    private JComponent buildContentBubble(MessageContent content, boolean isSelf, Component dialogOwner) {
        if (content.kind == MessageContent.Kind.IMAGE) {
            return buildImageCard(content, isSelf, dialogOwner);
        }
        if (content.kind == MessageContent.Kind.FILE) {
            return buildFileCard(content, isSelf, dialogOwner);
        }
        return buildTextBubble(content.text, isSelf);
    }

    private JComponent buildTextBubble(String text, boolean isSelf) {
        RoundedPanel bubble = new RoundedPanel(14, isSelf ? AppTheme.BUBBLE_SELF : AppTheme.BUBBLE_OTHER,
            new BorderLayout()) {
            @Override
            public Dimension getMaximumSize() {
                return getPreferredSize();
            }
        };
        if (!isSelf) {
            bubble.setBorderColor(AppTheme.BORDER);
        }
        bubble.setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));

        BubbleText area = new BubbleText(text, maxBubbleWidth);
        textBubbles.add(area);
        bubble.add(area, BorderLayout.CENTER);
        return bubble;
    }

    private JComponent buildImageCard(MessageContent content, boolean isSelf, Component dialogOwner) {
        RoundedPanel card = new RoundedPanel(14, isSelf ? AppTheme.BUBBLE_SELF : AppTheme.BUBBLE_OTHER,
            new BorderLayout(0, 6)) {
            @Override
            public Dimension getMaximumSize() {
                return getPreferredSize();
            }
        };
        card.setBorderColor(isSelf ? new Color(0xBF, 0xDB, 0xFE) : AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        ImageIcon thumb = content.fileId != null ? FileMessageHandler.getImage(content.fileId) : null;
        if (thumb != null && thumb.getIconWidth() > 0 && thumb.getIconHeight() > 0) {
            ImagePreview preview = new ImagePreview(thumb.getImage(), thumb.getIconWidth(), thumb.getIconHeight());
            preview.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            preview.setToolTipText("点击查看原图");
            preview.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        ImageViewer viewer = new ImageViewer(dialogOwner, content.fileId, content.fileName);
                        viewer.setVisible(true);
                    }
                }
            });
            card.add(preview, BorderLayout.CENTER);
        } else {
            JPanel placeholder = new RoundedPanel(10, AppTheme.BG, new BorderLayout());
            placeholder.setPreferredSize(new Dimension(200, 96));
            JLabel lbl = new JLabel(content.expired ? "图片已不可用（重启后临时文件已清理）" : "图片已不可用",
                SwingConstants.CENTER);
            lbl.setFont(AppTheme.uiFont(Font.PLAIN, 12f));
            lbl.setForeground(AppTheme.TEXT_MUTED);
            placeholder.add(lbl, BorderLayout.CENTER);
            card.add(placeholder, BorderLayout.CENTER);
        }

        String metaText = content.fileName + (content.fileSize > 0 ? " · " + AppTheme.formatBytes(content.fileSize) : "");
        JLabel caption = new JLabel(metaText);
        caption.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        caption.setForeground(AppTheme.TEXT_MUTED);
        card.add(caption, BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildFileCard(MessageContent content, boolean isSelf, Component dialogOwner) {
        RoundedPanel card = new RoundedPanel(14, AppTheme.CARD, new BorderLayout(12, 0)) {
            @Override
            public Dimension getMaximumSize() {
                Dimension pref = getPreferredSize();
                return new Dimension(Math.max(300, pref.width), pref.height);
            }
        };
        card.setBorderColor(AppTheme.BORDER);
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        String ext = extractExtension(content.fileName);
        FileTypeIcon icon = new FileTypeIcon(ext);

        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setOpaque(false);

        JLabel nameLabel = new JLabel(truncateName(content.fileName, 28));
        nameLabel.setFont(AppTheme.uiFont(Font.BOLD, 13f));
        nameLabel.setForeground(AppTheme.TEXT);
        nameLabel.setToolTipText(content.fileName);
        nameLabel.setAlignmentX(LEFT_ALIGNMENT);

        String statusStr = content.expired
            ? "已过期，请对方重新发送"
            : (isSelf ? "已发送" : "已通过 SHA-256 校验");
        String subStr = (content.fileSize > 0 ? AppTheme.formatBytes(content.fileSize) + " · " : "") + statusStr;
        JLabel subLabel = new JLabel(subStr);
        subLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
        subLabel.setForeground(content.expired ? AppTheme.TEXT_MUTED : (isSelf ? AppTheme.ACCENT : AppTheme.SUCCESS));
        subLabel.setAlignmentX(LEFT_ALIGNMENT);

        info.add(nameLabel);
        info.add(Box.createVerticalStrut(2));
        info.add(subLabel);

        if (content.description != null && !content.description.trim().isEmpty()) {
            JLabel descLabel = new JLabel(content.description.trim());
            descLabel.setFont(AppTheme.uiFont(Font.PLAIN, 11.5f));
            descLabel.setForeground(AppTheme.TEXT_MUTED);
            descLabel.setAlignmentX(LEFT_ALIGNMENT);
            info.add(Box.createVerticalStrut(2));
            info.add(descLabel);
        }

        JButton saveBtn = new JButton(content.expired ? "不可用" : "保存");
        if (content.expired) {
            AppTheme.secondary(saveBtn);
            saveBtn.setEnabled(false);
        } else {
            AppTheme.primary(saveBtn);
            saveBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            saveBtn.addActionListener(e -> FileMessageHandler.downloadFile(content.fileId, dialogOwner));
        }
        saveBtn.setFont(AppTheme.uiFont(Font.BOLD, 12f));

        JPanel btnWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        btnWrap.setOpaque(false);
        btnWrap.add(saveBtn);

        card.add(icon, BorderLayout.WEST);
        card.add(info, BorderLayout.CENTER);
        card.add(btnWrap, BorderLayout.EAST);
        return card;
    }

    private static String extractExtension(String name) {
        if (name == null) {
            return "FILE";
        }
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            return "FILE";
        }
        String ext = name.substring(dot + 1).toUpperCase();
        return ext.length() > 4 ? ext.substring(0, 4) : ext;
    }

    private static String truncateName(String name, int maxLen) {
        if (name == null || name.length() <= maxLen) {
            return name;
        }
        return name.substring(0, maxLen - 3) + "...";
    }

    public void scrollToBottom() {
        if (hostScrollPane == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            JScrollBar bar = hostScrollPane.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        }));
    }

    private void refreshAndScroll(boolean scroll) {
        revalidate();
        repaint();
        if (scroll) {
            scrollToBottom();
        }
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(48, visibleRect.height - 32);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    private static final class MessageRow extends JPanel {
        @Override
        public Dimension getMaximumSize() {
            Dimension pref = getPreferredSize();
            return new Dimension(Integer.MAX_VALUE, pref.height);
        }
    }

    private static final class BubbleText extends JTextArea {
        private int maxWidth;

        BubbleText(String text, int maxWidth) {
            super(text == null ? "" : text);
            this.maxWidth = Math.max(120, maxWidth);
            setEditable(false);
            setOpaque(false);
            setLineWrap(true);
            setWrapStyleWord(true);
            setFont(AppTheme.uiFont(Font.PLAIN, 13.5f));
            setForeground(AppTheme.TEXT);
            setBorder(BorderFactory.createEmptyBorder());
        }

        void setMaxWidth(int maxWidth) {
            this.maxWidth = Math.max(120, maxWidth);
            revalidate();
        }

        @Override
        public Dimension getPreferredSize() {
            String txt = getText();
            FontMetrics fm = getFontMetrics(getFont());
            Insets insets = getInsets();
            int padX = insets.left + insets.right + 4;
            int padY = insets.top + insets.bottom;

            int natural = 0;
            if (txt != null && !txt.isEmpty()) {
                String[] lines = txt.split("\n", -1);
                for (String line : lines) {
                    natural = Math.max(natural, fm.stringWidth(line));
                }
            }
            int w = Math.max(24, Math.min(natural + padX, maxWidth));

            View rootView = getUI().getRootView(this);
            rootView.setSize(Math.max(1, w - padX), Float.MAX_VALUE);
            int h = Math.max(fm.getHeight(), (int) Math.ceil(rootView.getPreferredSpan(View.Y_AXIS))) + padY;
            return new Dimension(w, h);
        }
    }

    private static final class ImagePreview extends JComponent {
        private final Image image;
        private final int drawW;
        private final int drawH;

        ImagePreview(Image image, int srcW, int srcH) {
            this.image = image;
            double scale = Math.min(1.0, Math.min(MAX_THUMB_SIDE / (double) srcW, MAX_THUMB_SIDE / (double) srcH));
            this.drawW = Math.max(48, (int) Math.round(srcW * scale));
            this.drawH = Math.max(48, (int) Math.round(srcH * scale));
            Dimension d = new Dimension(drawW, drawH);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.setClip(new RoundRectangle2D.Float(0, 0, drawW, drawH, 10, 10));
                g2.drawImage(image, 0, 0, drawW, drawH, null);
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class FileTypeIcon extends JComponent {
        private final String ext;

        FileTypeIcon(String ext) {
            this.ext = ext;
            Dimension d = new Dimension(40, 44);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(AppTheme.ACCENT_SOFT);
                g2.fillRoundRect(0, 0, 40, 44, 10, 10);
                g2.setColor(AppTheme.ACCENT);
                g2.drawRoundRect(0, 0, 39, 43, 10, 10);

                g2.setFont(AppTheme.uiFont(Font.BOLD, 10.5f));
                FontMetrics fm = g2.getFontMetrics();
                int x = (40 - fm.stringWidth(ext)) / 2;
                int y = (44 - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(ext, x, y);
            } finally {
                g2.dispose();
            }
        }
    }
}
