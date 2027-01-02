package dev.miacademia.helpdesk.assignment;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** Part 2: how many tickets each technician has finished recently. The rules are in the guide. */
public class ShiftPanel {

    /** @param window how far back it looks; whole minutes, such as one hour */
    public ShiftPanel(Duration window) {
    }

    public void finished(String technicianId, Instant at) {
        throw new UnsupportedOperationException("TODO");
    }

    public Map<String, Long> recent(Instant now) {
        throw new UnsupportedOperationException("TODO");
    }
}
