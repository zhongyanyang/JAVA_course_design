package info;

import java.io.Serializable;

/** Protocol type 10. DATA payloads contain at most 64 KiB. */
public class Transfer_info implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int TYPE = 10;
    public String stage; // BEGIN, DATA, END, CANCEL, ACK, RECEIVED, ERROR
    public String id, fileName, from, to, description, sha256, error;
    public long size, offset;
    public byte[] data;
    public boolean group;
    public int groupId;
    public static encap_info message(Transfer_info transfer) {
        encap_info message = new encap_info();
        message.set_type(TYPE); message.set_transfer_info(transfer);
        return message;
    }
    public Transfer_info reply(String stage) {
        Transfer_info reply = new Transfer_info();
        reply.id = id; reply.stage = stage; reply.offset = offset; reply.error = error;
        return reply;
    }
}
