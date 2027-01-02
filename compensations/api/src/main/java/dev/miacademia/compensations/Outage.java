package dev.miacademia.compensations;

import java.time.Instant;

/** Time without service. {@code end} is null while it is not fixed. */
public record Outage(Instant start, Instant end) {}
