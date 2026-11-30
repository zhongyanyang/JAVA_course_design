package client.view;

import java.awt.GraphicsEnvironment;
import javax.swing.SwingUtilities;

/**
 * 文件传输进度适配器：兼容原有接口，并将任务统一接入 TransferCenter。
 */
public final class TransferProgress {
    private final boolean silent;
    private volatile boolean cancelled;
    private volatile boolean finished;
    private TransferCenter.TransferItemPanel itemPanel;
    private volatile String attachedFileId;

    public TransferProgress(String title, String name, Runnable cancel) {
        this.silent = GraphicsEnvironment.isHeadless() || Boolean.getBoolean("chat.test.silent");
        if (silent) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            itemPanel = TransferCenter.addItem(title, name, () -> {
                cancelled = true;
                if (cancel != null) {
                    cancel.run();
                }
            });
            if (attachedFileId != null) {
                itemPanel.attachFile(attachedFileId);
            }
            TransferCenter.showCenter();
        });
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public void attachFile(String fileId) {
        attachedFileId = fileId;
        if (silent) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (itemPanel != null) {
                itemPanel.attachFile(fileId);
            }
        });
    }

    public void update(long bytes, long size) {
        if (silent) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (itemPanel != null && !finished) {
                itemPanel.updateProgress(bytes, size);
            }
        });
    }

    public void finish(String result, boolean success) {
        finished = true;
        if (silent) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (itemPanel != null) {
                itemPanel.finishTransfer(result, success);
            }
        });
    }
}
