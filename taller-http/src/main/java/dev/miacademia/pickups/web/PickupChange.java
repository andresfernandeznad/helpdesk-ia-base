package dev.miacademia.pickups.web;

import java.time.OffsetDateTime;

/** Only what arrives is changed. */
public record PickupChange(String address, OffsetDateTime collectAt, String notes) {
}
