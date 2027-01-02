package dev.miacademia.outages.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.outages.CompensationReport;
import dev.miacademia.outages.model.Plan;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What the program did before the refactor, with fewer than three faults. */
class SameCompensationTest {

    @ParameterizedTest
    @CsvSource({
            "FIBRA,   2026-04-03T10:00, 2026-04-03T14:30, 2,25",
            "BASICO,  2026-04-03T10:00, 2026-04-03T10:50, 0,50",
            "FIBRA,   2026-04-11T02:00, 2026-04-11T07:00, 1,50",
            "FIBRA,   2026-04-11T05:59, 2026-04-11T08:59, 1,50",
            "NEGOCIO, 2026-04-22T18:00, 2026-04-22T18:59, 1,96",
            "NEGOCIO, 2026-04-22T18:00, 2026-04-22T19:00, 5,00",
            "NEGOCIO, 2026-04-22T04:00, 2026-04-22T05:40, 1,66",
            "NEGOCIO, 2026-04-22T18:00, 2026-04-22T19:01, 5,05",
            "ADSL,    2026-04-03T09:00, 2026-04-03T12:00, 2,25",
            "BASICO,  2026-04-01T06:00, 2026-04-09T06:00, 24,00",
    })
    void faults(Plan plan, String start, String end, String euros, String cents) {
        assertThat(Scenario.compensation(plan, Scenario.fault(start, end))).isEqualTo(euros + "," + cents);
    }

    @Test
    void plannedWorkUpToFourHoursIsNotCompensated() {
        assertThat(Scenario.compensation(Plan.FIBRA, Scenario.planned("2026-04-15T09:00", "2026-04-15T13:00"))).isEqualTo("0,00");
        assertThat(Scenario.compensation(Plan.FIBRA, Scenario.planned("2026-04-15T09:00", "2026-04-15T13:01"))).isEqualTo("2,00");
        assertThat(Scenario.compensation(Plan.FIBRA, Scenario.planned("2026-04-15T01:00", "2026-04-15T06:00"))).isEqualTo("1,25");
    }

    @Test
    void outagesBeforeTheContractDoNotCount() {
        var outage = Scenario.fault("2026-04-15T09:00", "2026-04-15T11:00");

        assertThat(Scenario.compensation(Scenario.customer("C-1", "6", Plan.FIBRA, "2026-04-16"), Scenario.APRIL, outage)).isEqualTo("0,00");
        assertThat(Scenario.compensation(Scenario.customer("C-1", "6", Plan.FIBRA, "2026-04-15"), Scenario.APRIL, outage)).isEqualTo("1,00");
    }

    @Test
    void keepsTheFormatForAccounting() {
        var customer = Scenario.customer("C-1", "6", Plan.FIBRA, "2020-01-01");

        assertThat(new CompensationReport().lines(List.of(customer), List.of(Scenario.fault("2026-04-03T10:00", "2026-04-03T14:30")), Scenario.APRIL))
                .containsExactly("C-1;Ana;2,25", "TOTAL;2,25");
    }
}
