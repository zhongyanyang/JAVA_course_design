package client.handler;

import client.FileTransferClient;
import client.controller.ChatController;
import client.model.ClientModel;
import client.view.TransferProgress;
import info.*;
import java.awt.Component;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import javax.swing.*;

/** Completed transfers are disk-backed; saving and image decoding stay off the EDT. */
public class FileMessageHandler implements ClientMessageHandler {
    private final ClientModel model;
    private final ChatController controller;
    private static final Map<String,File_info> FILES = new ConcurrentHashMap<>();
    private static final Map<String,ImageIcon> IMAGES = new ConcurrentHashMap<>();
    private static volatile FileMessageHandler active;
    public FileMessageHandler(ClientModel model,ChatController controller) {
        this.model=model;this.controller=controller;active=this;
    }
    public static void acceptTransferred(File_info file) {
        FileMessageHandler handler=active;
        if (handler==null) return;
        encap_info message=new encap_info();message.set_file_info(file);handler.handle(message);
    }
    @Override public void handle(encap_info message) {
        File_info file=message.get_file_info();
        if (file==null || file.getFileId()==null || controller==null) return;
        FILES.put(file.getFileId(),file);
        if (file.isImage()) {
            new SwingWorker<ImageIcon,Void>() {
                @Override protected ImageIcon doInBackground() { return loadThumbnail(file.getFileId()); }
                @Override protected void done() {
                    try { ImageIcon icon=get();if(icon!=null) IMAGES.put(file.getFileId(),icon); } catch(Exception ignored) {}
                    display(file);
                }
            }.execute();
        } else SwingUtilities.invokeLater(() -> display(file));
    }
    public static void clearSession() { active=null; FILES.clear(); IMAGES.clear(); }
    private void display(File_info file) {
        if (active != this || !model.isLoggedIn()) return;
        Chat_info chat=new Chat_info();chat.setType(file.isGroupFile());chat.setGroup_id(file.getGroupId());
        chat.setFrom_username(file.getFromUsername());chat.setTo_username(file.getToUsername());chat.setTransfer_status(true);
        String text=(file.isImage()?"[图片] ":"[文件] ")+file.getFileName()+" ("+file.getFileSize()+" 字节)";
        if (file.isImage()) text+=System.lineSeparator()+"[图片ID:"+file.getFileId()+"]";
        text+=System.lineSeparator()+"[点击此处下载文件: "+file.getFileId()+"]";
        chat.setText(text);controller.onNewMessage(chat);
    }
    public static File_info getFileInfo(String id) { return FILES.get(id); }
    public static boolean downloadFile(String id) {
        return downloadFile(null, id);
    }
    public static boolean downloadFile(Component parent, String id) {
        File_info file=FILES.get(id);Path source=FileTransferClient.localPath(id);
        if (file==null || source==null || !Files.isRegularFile(source)) {
            JOptionPane.showMessageDialog(parent,"文件已不可用，请重新发送");return false;
        }
        JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new File(file.getFileName()));
        if (chooser.showSaveDialog(parent)!=JFileChooser.APPROVE_OPTION) return false;
        Path target=chooser.getSelectedFile().toPath();
        if (target.toAbsolutePath().normalize().equals(source.toAbsolutePath().normalize())) return true;
        if (Files.exists(target) && JOptionPane.showConfirmDialog(parent,"覆盖已有文件？","保存文件",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return false;
        new SwingWorker<Void,Void>() {
            @Override protected Void doInBackground() throws Exception {
                // Write alongside the target first, leaving existing files intact on failure.
                Path parent=target.toAbsolutePath().getParent();
                Path staging=Files.createTempFile(parent,"chat-save-",".part");
                try { Files.copy(source,staging,StandardCopyOption.REPLACE_EXISTING);Files.move(staging,target,StandardCopyOption.REPLACE_EXISTING); }
                finally { Files.deleteIfExists(staging); }
                return null;
            }
            @Override protected void done() {
                if (parent != null && !parent.isDisplayable()) return;
                try {get();JOptionPane.showMessageDialog(parent,"文件已保存至："+target.toAbsolutePath());}
                catch(Exception e) {JOptionPane.showMessageDialog(parent,"保存失败："+e.getMessage());}
            }
        }.execute();
        return true;
    }
    public static ImageIcon getImage(String id) { return IMAGES.get(id); }
    private static ImageIcon loadThumbnail(String id) {
        Path path=FileTransferClient.localPath(id);if(path==null) return null;
        try (ImageInputStream in=ImageIO.createImageInputStream(path.toFile())) {
            java.util.Iterator<ImageReader> readers=ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            ImageReader reader=readers.next();
            try {
                reader.setInput(in,true,true);
                int sample=Math.max(1,(int)Math.ceil(Math.max(reader.getWidth(0),reader.getHeight(0))/300.0));
                ImageReadParam param=reader.getDefaultReadParam();param.setSourceSubsampling(sample,sample,0,0);
                BufferedImage image=reader.read(0,param);return image==null?null:new ImageIcon(image);
            } finally {reader.dispose();}
        } catch(Exception e) {return null;}
    }
}
