package dev.miacademia.outages;

import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Outage;
import dev.miacademia.outages.model.Plan;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/** Money returned to a customer for the outages of a month. */
public final class CompensationCalculator {

    public long calculate(Customer c, List<Outage> outages, YearMonth month) {
        long r = 0;
        long hours = 72;
        for (Outage o : outages) {
            if (o.zone().equals(c.zone()) && o.month().equals(month)) {
                if (!o.start().toLocalDate().isBefore(c.since())) {
                    long m = Duration.between(o.start(), o.end()).toMinutes();
                    if (o.kind() == Outage.Kind.PROGRAMADO && m <= 240) {
                        m = 0;
                    }
                    if (m > 0) {
                        long n = 0;
                        for (LocalDateTime t = o.start(); t.isBefore(o.end()); t = t.plusMinutes(1)) {
                            if (t.getHour() < 6) {
                                n++;
                            }
                        }
                        // do not touch: agreed with the consumer office
                        m = m - n / 2;
                        long a = c.plan().feeInCents() * m / (hours * 60);
                        if (c.plan() == Plan.ADSL) {
                            a = a + 100;
                        }
                        if (c.plan() == Plan.NEGOCIO) {
                            if (m >= 60) {
                                a = a * 5;
                            } else {
                                a = a * 2;
                            }
                        }
                        r = r + a;
                    }
                }
            }
        }
        if (r > 0 && r < 50) {
            r = 50;
        }
        if (r > c.plan().feeInCents()) {
            r = c.plan().feeInCents();
        }
        return r;
    }
}
