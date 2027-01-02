package dev.miacademia.visits;

import java.time.Instant;

/** A time at which a technician is free, with the way there already counted. */
public record Slot(long technicianId, String technician, String postcode, Instant startsAt) {}
