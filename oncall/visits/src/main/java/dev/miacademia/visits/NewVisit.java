package dev.miacademia.visits;

import java.time.Instant;

public record NewVisit(long customerId, long technicianId, Instant startsAt, int minutes, String notes) {}
