import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A small program whose memory only grows. Run it with "java -Xmx128m -Xlog:gc lab/Leak.java". */
public class Leak {

    record Session(String id, byte[] screen) {}

    private static final Map<String, Session> SESSIONS = new HashMap<>();

    static void visit() {
        var session = new Session(UUID.randomUUID().toString(), new byte[2_000]);
        SESSIONS.put(session.id(), session);
    }

    public static void main(String[] args) throws Exception {
        System.out.println("Process " + ProcessHandle.current().pid());
        for (int visits = 1; ; visits++) {
            visit();
            if (visits % 500 == 0) Thread.sleep(1_000);
        }
    }
}
