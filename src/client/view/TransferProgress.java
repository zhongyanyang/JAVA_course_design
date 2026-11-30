package client.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.net.Socket;
import java.text.NumberFormat;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.plaf.basic.BasicProgressBarUI;

/** Modeless file and image transfer status for the current login session. */
public final class TransferProgress {
    private static final int RECENT_LIMIT = 12;
    private static volatile TransferCenter currentCenter;

    private final TransferCenter center;
    private final boolean sending;
    private final AtomicBoolean refreshPosted = new AtomicBoolean();
    private final AtomicBoolean finished = new AtomicBoolean();
    private volatile boolean cancelled;
    private volatile ByteProgress latestProgress;
    private TransferRow row;

    public TransferProgress(String title, String name, Runnable cancel) {
        this(title, name, cancel, currentCenter);
    }

    public TransferProgress(String title, String name, Runnable cancel, Socket socket) {
        this(title, name, cancel, centerFor(socket));
    }

    private TransferProgress(String title, String name, Runnable cancel, TransferCenter center) {
        this.center = center;
        sending = "发送文件".equals(title);
        if (center != null) {
            SwingUtilities.invokeLater(() -> {
                if (center != currentCenter) return;
                row = new TransferRow(title, name, () -> requestCancel(cancel));
                center.add(row);
            });
        }
    }

    private static TransferCenter centerFor(Socket socket) {
        TransferCenter center = currentCenter;
        return center != null && center.socket == socket ? center : null;
    }

    public static void beginSession(Component parent) {
        beginSession(parent, null);
    }

    public static void beginSession(Component parent, Socket socket) {
        if (GraphicsEnvironment.isHeadless() || Boolean.getBoolean("chat.test.silent")) return;
        onEdt(() -> {
            endSession();
            Window owner = parent instanceof Window window ? window
                    : parent == null ? null : SwingUtilities.getWindowAncestor(parent);
            currentCenter = new TransferCenter(owner, socket);
        });
    }

    public static void endSession() {
        onEdt(() -> {
            TransferCenter center = currentCenter;
            currentCenter = null;
            if (center != null) center.close();
        });
    }

    public static void showWindow(Component parent) {
        onEdt(() -> {
            TransferCenter center = currentCenter;
            if (center != null) center.show(true, parent);
        });
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public void update(long bytes, long size) {
        if (center == null || center != currentCenter || finished.get()) return;
        latestProgress = new ByteProgress(bytes, size);
        // Fast transfers can complete many chunks between two repaints.
        if (refreshPosted.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                refreshPosted.set(false);
                if (!finished.get()) refresh();
            });
        }
    }

    public void finish(String result, boolean success) {
        if (center == null || !finished.compareAndSet(false, true)) return;
        SwingUtilities.invokeLater(() -> {
            if (!refresh()) return;
            row.complete(result, success, cancelled);
            center.completed(row);
            row = null;
        });
    }

    private boolean refresh() {
        if (center != currentCenter || row == null) return false;
        ByteProgress progress = latestProgress;
        if (progress != null) row.update(progress, sending);
        return true;
    }

    private void requestCancel(Runnable cancel) {
        if (finished.get() || cancelled) return;
        cancelled = true;
        row.cancelling();
        Thread worker = new Thread(cancel, "cancel-transfer");
        worker.setDaemon(true);
        worker.start();
    }

    private static void onEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) action.run();
        else SwingUtilities.invokeLater(action);
    }

    private record ByteProgress(long bytes, long size) {}

    private static final class TransferCenter {
        private final Window owner;
        private final Socket socket;
        private final JPanel rows = new JPanel();
        private final JLabel empty = UiTheme.label("暂无文件或图片传输", 14, Font.PLAIN, UiTheme.MUTED);
        private final Deque<TransferRow> recent = new ArrayDeque<>();
        private JDialog window;

        TransferCenter(Window owner, Socket socket) {
            this.owner = owner;
            this.socket = socket;
            rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
            rows.setOpaque(false);
        }

        void add(TransferRow row) {
            if (rows.getComponentCount() == 0) empty.setVisible(false);
            rows.add(row, 0);
            rows.revalidate();
            rows.repaint();
            show(false, owner);
        }

        void completed(TransferRow row) {
            recent.addLast(row);
            if (recent.size() > RECENT_LIMIT) {
                rows.remove(recent.removeFirst());
                rows.revalidate();
                rows.repaint();
            }
        }

        void show(boolean activate, Component parent) {
            if (window == null) {
                createWindow();
                window.setLocationRelativeTo(parent);
            }
            window.setAutoRequestFocus(activate);
            if (!window.isVisible()) window.setVisible(true);
            if (activate) window.toFront();
        }

        void close() {
            if (window != null) window.dispose();
            rows.removeAll();
            recent.clear();
        }

        private void createWindow() {
            window = new JDialog(owner, "传输中心", Dialog.ModalityType.MODELESS);
            window.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
            window.setMinimumSize(new Dimension(420, 280));
            window.setSize(560, 390);

            JPanel header = new JPanel(new BorderLayout(0, 6));
            header.setOpaque(false);
            header.add(UiTheme.label("传输中心", 23, Font.BOLD, UiTheme.TEXT), BorderLayout.NORTH);
            header.add(UiTheme.label("查看文件与图片的收发进度", 13, Font.PLAIN, UiTheme.MUTED), BorderLayout.CENTER);

            empty.setHorizontalAlignment(JLabel.CENTER);
            TransferList listArea = new TransferList();
            listArea.setBackground(UiTheme.BACKGROUND);
            listArea.add(rows, BorderLayout.NORTH);
            listArea.add(empty, BorderLayout.CENTER);
            empty.setVisible(rows.getComponentCount() == 0);

            JScrollPane scroll = new JScrollPane(listArea);
            UiTheme.styleScroll(scroll);
            scroll.getViewport().setBackground(UiTheme.BACKGROUND);
            scroll.setBorder(BorderFactory.createEmptyBorder());
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.getVerticalScrollBar().setUnitIncrement(24);

            JPanel content = new JPanel(new BorderLayout(0, 16));
            content.setBackground(UiTheme.BACKGROUND);
            content.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
            content.add(header, BorderLayout.NORTH);
            content.add(scroll, BorderLayout.CENTER);
            window.setContentPane(content);
        }
    }

    private static final class TransferList extends JPanel implements Scrollable {
        TransferList() {
            super(new BorderLayout());
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle area, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle area, int orientation, int direction) { return area.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getPreferredSize().height <= getParent().getHeight();
        }
    }

    private static final class TransferRow extends JPanel {
        private static final NumberFormat BYTE_FORMAT = NumberFormat.getIntegerInstance(Locale.CHINA);
        private final JProgressBar bar = new JProgressBar(0, 100);
        private final JLabel amount = UiTheme.label("等待传输", 12, Font.PLAIN, UiTheme.MUTED);
        private final JLabel percent = UiTheme.label("0%", 12, Font.BOLD, UiTheme.TEXT);
        private final JLabel status = UiTheme.label(" ", 12, Font.BOLD, UiTheme.MUTED);
        private final JButton cancel = UiTheme.button("取消", false);
        private Runnable onCancel;

        TransferRow(String title, String name, Runnable onCancel) {
            this.onCancel = onCancel;
            setLayout(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));

            JPanel card = new JPanel(new BorderLayout(0, 9));
            card.setBackground(UiTheme.SURFACE);
            card.setBorder(UiTheme.outline(11, 13, 11, 13));
            add(card, BorderLayout.CENTER);

            JLabel direction = UiTheme.label(title, 11, Font.BOLD, UiTheme.MUTED);
            JLabel filename = UiTheme.label("", 15, Font.BOLD, UiTheme.TEXT);
            filename.setText(name);
            filename.setToolTipText("文件名  " + name);

            JPanel identity = new JPanel(new BorderLayout(0, 4));
            identity.setOpaque(false);
            identity.add(direction, BorderLayout.NORTH);
            identity.add(filename, BorderLayout.CENTER);

            cancel.addActionListener(event -> {
                if (this.onCancel != null) this.onCancel.run();
            });
            cancel.getAccessibleContext().setAccessibleDescription("取消传输 " + name);
            JPanel header = new JPanel(new BorderLayout(12, 0));
            header.setOpaque(false);
            header.add(identity, BorderLayout.CENTER);
            header.add(cancel, BorderLayout.EAST);

            bar.setUI(new BasicProgressBarUI());
            bar.setBorderPainted(false);
            bar.setForeground(UiTheme.ACCENT);
            bar.setBackground(UiTheme.SURFACE_ALT);
            bar.setPreferredSize(new Dimension(0, 6));
            bar.getAccessibleContext().setAccessibleName(title + " " + name);

            JPanel progress = new JPanel(new BorderLayout(0, 6));
            progress.setOpaque(false);
            progress.add(bar, BorderLayout.NORTH);
            JPanel metrics = new JPanel(new BorderLayout(8, 0));
            metrics.setOpaque(false);
            percent.setHorizontalAlignment(JLabel.RIGHT);
            percent.setPreferredSize(new Dimension(percent.getFontMetrics(percent.getFont()).stringWidth("100%") + 2,
                    percent.getPreferredSize().height));
            metrics.add(amount, BorderLayout.CENTER);
            metrics.add(percent, BorderLayout.EAST);
            progress.add(metrics, BorderLayout.CENTER);

            status.setVisible(false);
            card.add(header, BorderLayout.NORTH);
            card.add(progress, BorderLayout.CENTER);
            card.add(status, BorderLayout.SOUTH);
        }

        void update(ByteProgress progress, boolean sending) {
            int percentage = progress.size() == 0 ? 100
                    : (int) Math.min(100, progress.bytes() * 100.0 / progress.size());
            bar.setValue(percentage);
            percent.setText(percentage + "%");
            amount.setText(BYTE_FORMAT.format(progress.bytes()) + " / " + BYTE_FORMAT.format(progress.size()) + " 字节 · "
                    + (sending ? "已确认" : "已接收"));
            if (percentage == 100 && !status.isVisible()) {
                setStatus(sending ? "等待接收端校验…" : "正在校验…");
            }
        }

        void cancelling() {
            cancel.setEnabled(false);
            setStatus("正在取消…");
        }

        void complete(String result, boolean success, boolean cancelled) {
            onCancel = null;
            cancel.setVisible(false);
            if (success) {
                bar.setForeground(UiTheme.SUCCESS);
                bar.setValue(100);
                percent.setText("100%");
                if (amount.getText().equals("等待传输")) amount.setText("0 / 0 字节");
            } else {
                bar.setForeground(cancelled ? UiTheme.MUTED : UiTheme.DANGER);
                if (amount.getText().equals("等待传输")) amount.setText("0 字节");
            }
            status.setForeground(success ? UiTheme.SUCCESS : cancelled ? UiTheme.MUTED : UiTheme.DANGER);
            setStatus(cancelled && !success ? "已取消" : result);
        }

        private void setStatus(String text) {
            status.setText(text);
            status.setToolTipText("状态  " + text);
            status.setVisible(true);
            revalidate();
        }
    }
}
