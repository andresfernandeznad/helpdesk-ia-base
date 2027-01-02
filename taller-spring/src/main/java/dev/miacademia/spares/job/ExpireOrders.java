package dev.miacademia.spares.job;

import org.springframework.stereotype.Component;

/** Expires the orders that nobody has confirmed. Not written yet: see the guide. */
@Component
public class ExpireOrders {

    /** Returns how many orders it has expired. */
    public int run() {
        return 0;
    }
}
