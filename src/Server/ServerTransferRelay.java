package Server;

import info.Transfer_info;
import io.FileIO;
import io.IOStream;
import java.net.Socket;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Routes every file byte through the server, with receiver acknowledgments. */
public final class ServerTransferRelay {
    private final ChatServer server;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private static final long MAX_SIZE = 10L * 1024 * 1024 * 1024;
    public ServerTransferRelay(ChatServer server) { this.server = server; }
    private static final class Session {
        final Socket owner;
        final List<Socket> recipients;
        final Transfer_info metadata;
        final MessageDigest digest;
        final Set<Socket> waiting = new HashSet<>();
        long offset;
        String phase;
        Session(Socket owner, List<Socket> recipients, Transfer_info metadata) throws Exception {
            this.owner = owner; this.recipients = recipients; this.metadata = metadata;
            digest = MessageDigest.getInstance("SHA-256");
        }
    }
    public void handle(String user, Socket socket, Transfer_info part) {
        if (part == null || part.id == null || part.id.length() > 64) return;
        try {
            if ("BEGIN".equals(part.stage)) { begin(user, socket, part); return; }
            Session state = sessions.get(part.id);
            if (state == null) { if (!"CANCEL".equals(part.stage)) error(socket, part, "传输不存在或已取消"); return; }
            synchronized (state) {
                if (sessions.get(part.id) != state) return;
                if ("RECEIVED".equals(part.stage)) {
                    if (!state.recipients.contains(socket)) return;
                    if (!Objects.equals(state.phase, part.description) || part.offset != state.offset) return;
                    state.waiting.remove(socket);
                    if (state.waiting.isEmpty()) acknowledge(state);
                    return;
                }
                if ("ERROR".equals(part.stage) || "CANCEL".equals(part.stage)) {
                    if (state.owner == socket || state.recipients.contains(socket)) abort(state, "传输取消或接收失败");
                    return;
                }
                if (state.owner != socket) return;
                if (!state.waiting.isEmpty()) throw new IllegalArgumentException("上一分块尚未确认");
                if ("DATA".equals(part.stage)) {
                    if (part.data == null || part.data.length == 0 || part.data.length > 65536 ||
                        part.offset != state.offset || state.offset + part.data.length > state.metadata.size)
                        throw new IllegalArgumentException("文件分块位置或长度错误");
                    state.digest.update(part.data);
                    state.offset += part.data.length;
                } else if ("END".equals(part.stage)) {
                    if (state.offset != state.metadata.size || !hex(state.digest.digest()).equals(part.sha256))
                        throw new IllegalArgumentException("文件长度或 SHA-256 校验失败");
                } else throw new IllegalArgumentException("未知文件消息");
                forward(state, part);
            }
        } catch (Exception e) {
            Session state = sessions.get(part.id);
            if (state != null && state.owner == socket) { synchronized (state) { abort(state, e.getMessage()); } }
            else error(socket, part, e.getMessage());
        }
    }
    private void begin(String user, Socket socket, Transfer_info part) throws Exception {
        if (!user.equals(part.from) || server.userSocketMap.get(user) != socket || part.size < 0 || part.size > MAX_SIZE ||
            part.fileName == null || part.fileName.isBlank() || part.fileName.contains("/") || part.fileName.contains("\\"))
            throw new IllegalArgumentException("文件元数据非法");
        List<String> targets;
        if (part.group) {
            targets = new FileIO().getGroupMembers(part.groupId);
            if (targets == null || !targets.contains(user)) throw new IllegalArgumentException("发送者不属于该群");
        } else { targets = Collections.singletonList(part.to); }
        List<Socket> recipients = new ArrayList<>();
        for (String target : new LinkedHashSet<>(targets)) {
            Socket peer = target == null ? null : server.userSocketMap.get(target);
            if (peer != null && peer != socket && !peer.isClosed()) recipients.add(peer);
        }
        if (recipients.isEmpty()) throw new IllegalArgumentException("没有在线接收者");
        Session state = new Session(socket, recipients, part);
        if (sessions.putIfAbsent(part.id, state) != null) throw new IllegalArgumentException("重复传输编号");
        synchronized (state) { forward(state, part); }
    }
    private void forward(Session state, Transfer_info part) {
        state.phase = part.stage;
        state.waiting.clear(); state.waiting.addAll(state.recipients);
        for (Socket peer : state.recipients) {
            if (!IOStream.writeMessage(peer, Transfer_info.message(part))) {
                abort(state, "接收者已断开"); return;
            }
        }
    }
    private void acknowledge(Session state) {
        Transfer_info ack = state.metadata.reply("ACK");
        ack.offset = state.offset; ack.description = state.phase;
        if (!IOStream.writeMessage(state.owner, Transfer_info.message(ack))) abort(state, "发送者已断开");
        else if ("END".equals(state.phase)) sessions.remove(state.metadata.id, state);
    }
    private void abort(Session state, String reason) {
        if (!sessions.remove(state.metadata.id, state)) return;
        Transfer_info failure = state.metadata.reply("ERROR"); failure.error = reason;
        for (Socket peer : state.recipients) IOStream.writeMessage(peer, Transfer_info.message(failure));
        IOStream.writeMessage(state.owner, Transfer_info.message(failure));
    }
    private void error(Socket peer, Transfer_info part, String reason) {
        Transfer_info failure = part.reply("ERROR"); failure.error = reason;
        IOStream.writeMessage(peer, Transfer_info.message(failure));
    }
    public void disconnect(Socket socket) {
        for (Session state : sessions.values()) {
            synchronized (state) {
                if (state.owner == socket || state.recipients.contains(socket)) abort(state, "连接中断，传输终止");
            }
        }
    }
    public static String hex(byte[] bytes) {
        StringBuilder value = new StringBuilder();
        for (byte b : bytes) value.append(String.format("%02x", b & 255));
        return value.toString();
    }
}
