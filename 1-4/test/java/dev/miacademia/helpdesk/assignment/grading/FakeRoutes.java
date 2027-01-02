package dev.miacademia.helpdesk.assignment.grading;

import dev.miacademia.helpdesk.assignment.RouteService;
import dev.miacademia.helpdesk.assignment.Technician;
import dev.miacademia.helpdesk.assignment.Ticket;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** A route service that behaves as the test asks, and remembers how it was used. */
final class FakeRoutes implements RouteService {

    final AtomicInteger running = new AtomicInteger();
    final AtomicInteger mostAtOnce = new AtomicInteger();
    final AtomicInteger calls = new AtomicInteger();
    final AtomicInteger interrupted = new AtomicInteger();
    final Set<String> down = ConcurrentHashMap.newKeySet();
    final Set<String> stuck = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> minutes;
    private final Duration delay;

    FakeRoutes(Duration delay, Map<String, Integer> minutes) {
        this.delay = delay;
        this.minutes = minutes;
    }

    @Override
    public int minutes(Technician technician, Ticket ticket) throws InterruptedException {
        calls.incrementAndGet();
        mostAtOnce.accumulateAndGet(running.incrementAndGet(), Math::max);
        try {
            if (down.contains(technician.id())) throw new IllegalStateException("The route service is down");
            Thread.sleep(stuck.contains(technician.id()) ? Duration.ofMinutes(10) : delay);
            return minutes.getOrDefault(technician.id(), 30);
        } catch (InterruptedException e) {
            interrupted.incrementAndGet();
            throw e;
        } finally {
            running.decrementAndGet();
        }
    }
}
