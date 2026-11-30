package client.view.chat;

import client.FileTransferClient;
import client.handler.FileMessageHandler;
import ui.AppTheme;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;

/**
 * 非模态高清原图查看器：在后台线程从本地临时文件解码（最长边限制 4096），支持适应窗口与原始大小切换。
 */
public final class ImageViewer extends JDialog {
    private static final int MAX_DIMENSION = 4096;

    private final String fileId;
    private final JLabel imageLabel;
    private final JButton modeButton;
    private BufferedImage fullImage;
    private boolean fitToWindow = true;

    public ImageViewer(Component owner, String fileId, String title) {
        super(owner instanceof java.awt.Window ? (java.awt.Window) owner : null,
            title == null || title.isEmpty() ? "图片查看" : title,
            ModalityType.MODELESS);
        this.fileId = fileId;

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int initW = Math.min(900, Math.max(520, (int) (screen.width * 0.72)));
        int initH = Math.min(720, Math.max(420, (int) (screen.height * 0.75)));
        setSize(initW, initH);
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(AppTheme.BG);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        toolbar.setBackground(AppTheme.CARD);
        toolbar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER));

        modeButton = new JButton("原始大小");
        AppTheme.secondary(modeButton);
        modeButton.setEnabled(false);
        modeButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        modeButton.addActionListener(e -> toggleMode());

        JButton saveButton = new JButton("另存为");
        AppTheme.primary(saveButton);
        saveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        saveButton.addActionListener(e -> FileMessageHandler.downloadFile(fileId, this));

        JButton closeButton = new JButton("关闭");
        AppTheme.ghost(closeButton);
        closeButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeButton.addActionListener(e -> dispose());

        toolbar.add(modeButton);
        toolbar.add(saveButton);
        toolbar.add(closeButton);

        imageLabel = new JLabel("加载中...", SwingConstants.CENTER);
        imageLabel.setFont(AppTheme.uiFont(Font.PLAIN, 14f));
        imageLabel.setForeground(AppTheme.TEXT_MUTED);

        JScrollPane scrollPane = new JScrollPane(imageLabel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(new java.awt.Color(0x11, 0x18, 0x27));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(16);

        root.add(toolbar, BorderLayout.NORTH);
        root.add(scrollPane, BorderLayout.CENTER);
        setContentPane(root);

        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (fitToWindow && fullImage != null) {
                    renderImage();
                }
            }
        });

        loadFullImage();
    }

    private void loadFullImage() {
        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                Path path = FileTransferClient.localPath(fileId);
                if (path == null || !Files.isRegularFile(path)) {
                    throw new IllegalStateException("图片文件已过期或不可用");
                }
                try (ImageInputStream in = ImageIO.createImageInputStream(path.toFile())) {
                    Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
                    if (!readers.hasNext()) {
                        throw new IllegalStateException("不支持的图片格式");
                    }
                    ImageReader reader = readers.next();
                    try {
                        reader.setInput(in, true, true);
                        int w = reader.getWidth(0);
                        int h = reader.getHeight(0);
                        int sample = Math.max(1, (int) Math.ceil(Math.max(w, h) / (double) MAX_DIMENSION));
                        ImageReadParam param = reader.getDefaultReadParam();
                        param.setSourceSubsampling(sample, sample, 0, 0);
                        BufferedImage img = reader.read(0, param);
                        if (img == null) {
                            throw new IllegalStateException("图片解码失败");
                        }
                        return img;
                    } finally {
                        reader.dispose();
                    }
                }
            }

            @Override
            protected void done() {
                try {
                    fullImage = get();
                    modeButton.setEnabled(true);
                    imageLabel.setText(null);
                    renderImage();
                } catch (Exception ex) {
                    String msg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                    imageLabel.setIcon(null);
                    imageLabel.setText("无法加载图片：" + msg);
                }
            }
        }.execute();
    }

    private void toggleMode() {
        fitToWindow = !fitToWindow;
        modeButton.setText(fitToWindow ? "原始大小" : "适应窗口");
        renderImage();
    }

    private void renderImage() {
        if (fullImage == null) {
            return;
        }
        if (!fitToWindow) {
            imageLabel.setIcon(new ImageIcon(fullImage));
            imageLabel.revalidate();
            return;
        }
        int availW = Math.max(200, getWidth() - 40);
        int availH = Math.max(200, getHeight() - 100);
        int imgW = fullImage.getWidth();
        int imgH = fullImage.getHeight();
        double scale = Math.min(1.0, Math.min(availW / (double) imgW, availH / (double) imgH));
        int targetW = Math.max(1, (int) Math.round(imgW * scale));
        int targetH = Math.max(1, (int) Math.round(imgH * scale));
        if (scale >= 0.999) {
            imageLabel.setIcon(new ImageIcon(fullImage));
        } else {
            Image scaled = fullImage.getScaledInstance(targetW, targetH, Image.SCALE_SMOOTH);
            imageLabel.setIcon(new ImageIcon(scaled));
        }
        imageLabel.setPreferredSize(new Dimension(targetW, targetH));
        imageLabel.revalidate();
    }
}
