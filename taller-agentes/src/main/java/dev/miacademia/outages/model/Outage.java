package dev.miacademia.outages.model;

import java.time.LocalDateTime;
import java.time.YearMonth;

/** A cut in the service of one zone. Times are local. */
public record Outage(String id, String zone, LocalDateTime start, LocalDateTime end, Kind kind) {

    public enum Kind { AVERIA, PROGRAMADO }

    public YearMonth month() {
        return YearMonth.from(start);
    }
}
