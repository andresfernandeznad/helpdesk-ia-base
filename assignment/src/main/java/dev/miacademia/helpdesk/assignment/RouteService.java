package dev.miacademia.helpdesk.assignment;

/** An external service: slow, sometimes down, and it blocks us if we call it too many times at once. */
public interface RouteService {

    /** Minutes that the technician needs to get there. It waits for the network, and stops if interrupted. */
    int minutes(Technician technician, Ticket ticket) throws InterruptedException;
}
