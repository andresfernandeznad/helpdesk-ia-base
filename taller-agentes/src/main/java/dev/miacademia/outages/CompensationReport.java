package dev.miacademia.outages;

import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Outage;
import dev.miacademia.outages.util.Money;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** The file that the accounting program imports: id;name;amount. */
public final class CompensationReport {

    private final CompensationCalculator calculator = new CompensationCalculator();

    public List<String> lines(List<Customer> customers, List<Outage> outages, YearMonth month) {
        List<String> lines = new ArrayList<>();
        long total = 0;
        for (Customer customer : customers) {
            long cents = calculator.calculate(customer, outages, month);
            if (cents > 0) {
                lines.add(customer.id() + ";" + customer.name() + ";" + Money.format(cents));
                total += cents;
            }
        }
        lines.add("TOTAL;" + Money.format(total));
        return lines;
    }
}
