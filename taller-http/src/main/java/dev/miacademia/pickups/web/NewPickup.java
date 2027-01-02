package dev.miacademia.pickups.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.OffsetDateTime;

public record NewPickup(
        @NotBlank String reference,
        @NotBlank String shop,
        @NotBlank String address,
        @Positive @Max(30_000) int grams,
        @NotNull OffsetDateTime collectAt,
        String notes) {
}
