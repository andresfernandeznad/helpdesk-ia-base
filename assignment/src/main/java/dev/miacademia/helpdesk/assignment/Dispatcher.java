package dev.miacademia.helpdesk.assignment;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Decides who takes each ticket. Many threads use the same object at once.
 * The rules are in the guide; the names and parameters of these methods cannot change.
 */
public class Dispatcher implements AutoCloseable {

    /**
     * @param maxCalls     how many calls to the route service can be running at the same time
     * @param routeTimeout how long to wait for each call before giving up on its answer
     */
    public Dispatcher(List<Technician> technicians, RouteService routes, int maxCalls, Duration routeTimeout) {
    }

    /** Gives the ticket to the nearest technician with room, or to nobody if there is no room at all. */
    public Optional<Assignment> assign(Ticket ticket) throws InterruptedException {
        throw new UnsupportedOperationException("TODO");
    }

    /** Assigns many tickets, several at a time. Returns only the ones that got a technician. */
    public List<Assignment> assignAll(List<Ticket> tickets) throws InterruptedException {
        throw new UnsupportedOperationException("TODO");
    }

    /** The ticket is finished: its technician has room for another. Does nothing if nobody has it. */
    public void release(String ticketId) {
        throw new UnsupportedOperationException("TODO");
    }

    /** How many tickets each technician has now, including those with none. */
    public Map<String, Integer> load() {
        throw new UnsupportedOperationException("TODO");
    }

    /** Stops the calls that are still running. */
    @Override
    public void close() {
    }
}
