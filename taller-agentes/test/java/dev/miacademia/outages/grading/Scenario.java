package dev.miacademia.outages.grading;

import dev.miacademia.outages.CompensationReport;
import dev.miacademia.outages.model.Customer;
import dev.miacademia.outages.model.Outage;
import dev.miacademia.outages.model.Plan;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

final class Scenario {

    static final YearMonth APRIL = YearMonth.of(2026, 4);

    private Scenario() {
    }

    static Customer customer(String id, String phone, Plan plan, String since) {
        return new Customer(id, "Ana", phone, "Ribera", plan, LocalDate.parse(since));
    }

    static Outage fault(String start, String end) {
        return new Outage("A-1", "Ribera", LocalDateTime.parse(start), LocalDateTime.parse(end), Outage.Kind.AVERIA);
    }

    static Outage planned(String start, String end) {
        return new Outage("A-2", "Ribera", LocalDateTime.parse(start), LocalDateTime.parse(end), Outage.Kind.PROGRAMADO);
    }

    /** The amount of the only customer, or 0,00 when the report has no line for them. */
    static String compensation(Customer customer, YearMonth month, Outage... outages) {
        List<String> lines = new CompensationReport().lines(List.of(customer), List.of(outages), month);
        return Stream.of(lines.getFirst()).filter(line -> line.startsWith("C-1;")).map(line -> line.split(";")[2])
                .findFirst().orElse("0,00");
    }

    static String compensation(Plan plan, Outage... outages) {
        return compensation(customer("C-1", "600100201", plan, "2020-01-01"), APRIL, outages);
    }
}
