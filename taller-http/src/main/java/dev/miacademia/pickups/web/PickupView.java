package dev.miacademia.pickups.web;

import java.time.Instant;
import java.time.LocalDate;

/** "day" is the day on the courier's sheet. */
public record PickupView(String reference, String shop, String address, int grams, Instant collectAt, LocalDate day,
        String notes, String status) {
}
