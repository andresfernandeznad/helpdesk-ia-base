package dev.miacademia.routes;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** The workshops' program reads this JSON: names, formats and missing fields are a contract. */
public record Route(
        String zone,
        @JsonProperty("next_deliveries") List<LocalDate> nextDeliveries,
        LocalTime cutoff,
        BigDecimal surcharge,
        String notice) {
}
