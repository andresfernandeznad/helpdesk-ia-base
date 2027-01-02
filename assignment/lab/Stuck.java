import java.util.concurrent.locks.LockSupport;

/** A small program that stops answering. Run it with "java lab/Stuck.java" and find out why. */
public class Stuck {

    record Van(String name) {}

    static void swap(Van from, Van to) {
        synchronized (from) {
            LockSupport.parkNanos(200_000_000);
            synchronized (to) {
                System.out.println("Parts moved from " + from.name() + " to " + to.name());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("Process " + ProcessHandle.current().pid());
        var north = new Van("north");
        var south = new Van("south");
        var morning = new Thread(() -> swap(north, south), "morning-shift");
        var evening = new Thread(() -> swap(south, north), "evening-shift");
        morning.start();
        evening.start();
        morning.join();
        evening.join();
        System.out.println("Done");
    }
}
