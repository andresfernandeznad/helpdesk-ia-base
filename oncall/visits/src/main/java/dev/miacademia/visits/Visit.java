package dev.miacademia.visits;

import java.time.Instant;

/** One visit of a technician to the home of a customer. */
public record Visit(long id, String customer, String technician, Instant startsAt, int minutes, String notes) {}
