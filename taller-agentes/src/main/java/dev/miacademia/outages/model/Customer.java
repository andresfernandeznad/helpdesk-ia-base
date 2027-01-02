package dev.miacademia.outages.model;

import java.time.LocalDate;

/** A line under contract. The same person can have several, each with its own id. */
public record Customer(String id, String name, String phone, String zone, Plan plan, LocalDate since) {
}
