package Server;

import java.util.List;

/** The same server works with its original Swing view or a console for automated checks. */
public interface ServerEvents {
    void appendLog(String message);
    void updateUserList(List<String> users);
    static ServerEvents console() {
        return new ServerEvents() {
            public void appendLog(String message) { System.out.println(message); }
            public void updateUserList(List<String> users) { System.out.println("ONLINE " + users); }
        };
    }
}
