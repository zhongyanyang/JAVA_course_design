package client;

import client.handler.FileMessageHandler;
import client.view.TransferProgress;
import info.*;
import io.IOStream;
import java.io.*;
import java.net.Socket;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.SwingUtilities;

/** Disk-backed, bounded-memory file transfer, shared by file and image actions. */
public final class FileTransferClient {
    private static final Map<Socket,FileTransferClient> CLIENTS = new ConcurrentHashMap<>();
    private static final Map<String,Path> LOCAL = new ConcurrentHashMap<>();
    private final Socket socket;
    private final Map<String,Path> receivedFiles = new ConcurrentHashMap<>();
    private final ExecutorService sender = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r,"file-transfer"); t.setDaemon(true); return t;
    });
    private final Map<String,BlockingQueue<Transfer_info>> replies = new ConcurrentHashMap<>();
    private final Map<String,Incoming> incoming = new ConcurrentHashMap<>();
    private static final class Incoming {
        final Transfer_info meta;
        final Path partial;
        final OutputStream out;
        final MessageDigest digest;
        final TransferProgress progress;
        long offset;
        Incoming(Transfer_info meta, Runnable cancel, Socket socket) throws Exception {
            this.meta = meta; partial = Files.createTempFile("chat-receive-", ".part");
            out = Files.newOutputStream(partial); digest = MessageDigest.getInstance("SHA-256");
            progress = new TransferProgress("接收文件",meta.fileName,cancel,socket);
        }
        void discard() {
            try { out.close(); Files.deleteIfExists(partial); } catch (IOException ignored) {}
        }
    }
    private FileTransferClient(Socket socket) { this.socket = socket; }
    public static FileTransferClient forSocket(Socket socket) { return CLIENTS.computeIfAbsent(socket,FileTransferClient::new); }
    public static Path localPath(String id) { return LOCAL.get(id); }
    /** Completed files received by this connection (never the sender source path). */
    public Path receivedPath(String id) { return receivedFiles.get(id); }
    public static void release(Socket socket) {
        FileTransferClient client = CLIENTS.remove(socket);
        if (client != null) {
            for (Incoming i : client.incoming.values()) { i.discard(); i.progress.finish("连接已断开",false); }
            client.incoming.clear();
            for (Map.Entry<String,BlockingQueue<Transfer_info>> e : client.replies.entrySet()) {
                Transfer_info error = new Transfer_info(); error.id=e.getKey(); error.stage="ERROR"; error.error="连接已断开";
                e.getValue().offer(error);
            }
            client.sender.shutdownNow();
        }
    }
    public boolean send(String from, String to, boolean group, int groupId, File file, String description) {
        if (socket.isClosed() || file == null || !file.isFile()) return false;
        try { sender.submit(() -> transmit(from,to,group,groupId,file,description)); return true; }
        catch (RejectedExecutionException e) { return false; }
    }
    private void transmit(String from,String to,boolean group,int groupId,File file,String description) {
        Transfer_info meta = new Transfer_info();
        meta.stage="BEGIN"; meta.id=UUID.randomUUID().toString(); meta.fileName=file.getName(); meta.size=file.length();
        meta.from=from; meta.to=to; meta.group=group; meta.groupId=groupId; meta.description=description;
        BlockingQueue<Transfer_info> queue = new LinkedBlockingQueue<>(); replies.put(meta.id,queue);
        TransferProgress progress = new TransferProgress("发送文件",meta.fileName,() -> cancel(meta),socket);
        try (InputStream input = Files.newInputStream(file.toPath())) {
            exchange(meta,queue,progress,0);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] buffer=new byte[65536]; long offset=0; int count;
            while ((count=input.read(buffer)) != -1) {
                Transfer_info data=meta.reply("DATA"); data.offset=offset; data.data=Arrays.copyOf(buffer,count);
                digest.update(buffer,0,count);
                exchange(data,queue,progress,offset+count);
                offset+=count; progress.update(offset,meta.size);
            }
            if (offset!=meta.size) throw new IOException("发送期间文件大小发生变化");
            Transfer_info end=meta.reply("END"); end.offset=offset; end.sha256=hex(digest.digest());
            exchange(end,queue,progress,offset);
            LOCAL.put(meta.id,file.toPath().toAbsolutePath());
            File_info info=metadata(meta); info.setInfoOnly(true);
            SwingUtilities.invokeLater(() -> MessageListener.notifyFileMessage(info,new Chat_info()));
            progress.finish("传输完成，所有接收端已校验文件",true);
        } catch (Exception e) {
            cancel(meta); progress.finish("传输失败："+e.getMessage(),false);
        } finally { replies.remove(meta.id); }
    }
    private void exchange(Transfer_info part,BlockingQueue<Transfer_info> queue,TransferProgress progress,long expected) throws Exception {
        if (progress.isCancelled() || Thread.currentThread().isInterrupted()) throw new IOException("用户取消");
        if (!IOStream.writeMessage(socket,Transfer_info.message(part))) throw new IOException("连接已断开");
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime()<deadline) {
            if (progress.isCancelled()) throw new IOException("用户取消");
            Transfer_info reply=queue.poll(200,TimeUnit.MILLISECONDS);
            if (reply==null) continue;
            if ("ERROR".equals(reply.stage)) throw new IOException(reply.error);
            if ("ACK".equals(reply.stage) && expected==reply.offset && part.stage.equals(reply.description)) return;
        }
        throw new IOException("等待接收端确认超时");
    }
    private void cancel(Transfer_info meta) { IOStream.writeMessage(socket,Transfer_info.message(meta.reply("CANCEL"))); }
    public void handle(Transfer_info part) {
        if (part==null || part.id==null) return;
        BlockingQueue<Transfer_info> queue=replies.get(part.id);
        if ("ACK".equals(part.stage) || "ERROR".equals(part.stage)) {
            if (queue!=null) queue.offer(part);
            if ("ERROR".equals(part.stage)) {
                Incoming state=incoming.remove(part.id);
                if (state!=null) { state.discard(); state.progress.finish("传输失败："+part.error,false); }
            }
            return;
        }
        try {
            if ("BEGIN".equals(part.stage)) {
                if (part.size<0 || part.size>10L*1024*1024*1024 || incoming.containsKey(part.id)) throw new IOException("文件信息非法");
                incoming.put(part.id,new Incoming(part,() -> cancel(part),socket));
                received(part,0); return;
            }
            Incoming state=incoming.get(part.id);
            if (state==null) throw new IOException("没有对应的接收任务");
            if (state.progress.isCancelled()) throw new IOException("用户取消接收");
            if ("DATA".equals(part.stage)) {
                if (part.offset!=state.offset || part.data==null || part.data.length>65536 || state.offset+part.data.length>state.meta.size)
                    throw new IOException("文件分块不完整");
                state.out.write(part.data); state.digest.update(part.data); state.offset+=part.data.length;
                state.progress.update(state.offset,state.meta.size); received(part,state.offset);
            } else if ("END".equals(part.stage)) {
                state.out.close();
                if (state.offset!=state.meta.size || !hex(state.digest.digest()).equals(part.sha256)) throw new IOException("SHA-256 校验失败");
                Path ready=state.partial.resolveSibling(state.partial.getFileName()+".ready");
                Files.move(state.partial,ready); receivedFiles.put(part.id,ready); LOCAL.put(part.id,ready); ready.toFile().deleteOnExit();
                incoming.remove(part.id); state.progress.finish("接收完成，SHA-256 校验通过",true);
                received(part,state.offset);
                FileMessageHandler.acceptTransferred(metadata(state.meta));
            } else throw new IOException("未知文件消息");
        } catch (Exception e) {
            Incoming state=incoming.remove(part.id);
            if (state!=null) {state.discard();state.progress.finish("接收失败："+e.getMessage(),false);}
            Transfer_info error=part.reply("ERROR");error.error=e.getMessage();
            IOStream.writeMessage(socket,Transfer_info.message(error));
        }
    }
    private void received(Transfer_info part,long offset) {
        Transfer_info reply=part.reply("RECEIVED"); reply.description=part.stage;reply.offset=offset;
        IOStream.writeMessage(socket,Transfer_info.message(reply));
    }
    public static File_info metadata(Transfer_info meta) {
        File_info info=new File_info(); info.setFileId(meta.id); info.setFileName(meta.fileName);info.setFileSize(meta.size);
        info.setFromUsername(meta.from);info.setToUsername(meta.to);info.setGroupFile(meta.group);info.setGroupId(meta.groupId);
        info.setFileDescription(meta.description);return info;
    }
    private static String hex(byte[] bytes) {StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format("%02x",b&255));return s.toString();}
}
