package io;

import java.io.*;
import java.net.Socket;

/** Length-prefixed objects. One reader per socket; concurrent writers share its monitor. */
public final class IOStream {
    private static final int MAX_FRAME = 1024 * 1024;
    private IOStream() {}
    public static Object readMessage(Socket socket) {
        try {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            int length = in.readInt();
            if (length <= 0 || length > MAX_FRAME) throw new IOException("Invalid frame length");
            byte[] bytes = new byte[length];
            in.readFully(bytes);
            try (ObjectInputStream objects = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
                objects.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "maxdepth=32;maxrefs=100000;maxarray=1048576;info.*;java.base/*;!*"));
                return objects.readObject();
            }
        } catch (IOException | ClassNotFoundException e) {
            close(socket);
            return null;
        }
    }
    public static boolean writeMessage(Socket socket, Object message) {
        if (socket == null || socket.isClosed()) return false;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream objects = new ObjectOutputStream(bytes)) { objects.writeObject(message); }
            if (bytes.size() > MAX_FRAME) throw new IOException("Use chunked file transfer");
            synchronized (socket) {
                DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                out.writeInt(bytes.size());
                bytes.writeTo(out);
                out.flush();
            }
            return true;
        } catch (IOException e) { close(socket); return false; }
    }
    public static void close(Socket socket) {
        if (socket != null) try { socket.close(); } catch (IOException ignored) {}
    }
}
