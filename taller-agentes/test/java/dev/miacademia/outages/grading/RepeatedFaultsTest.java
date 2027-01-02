package dev.miacademia.outages.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.outages.model.Outage;
import dev.miacademia.outages.model.Plan;
import java.time.LocalDateTime;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class RepeatedFaultsTest {

    private static final YearMonth MAY = YearMonth.of(2026, 5);

    private static Outage fault(int day, int hours) {
        return Scenario.fault("2026-05-%02dT10:00".formatted(day), "2026-05-%02dT%02d:00".formatted(day, 10 + hours));
    }

    private static String may(Plan plan, String since, Outage... outages) {
        return Scenario.compensation(Scenario.customer("C-1", "6", plan, since), MAY, outages);
    }

    @Test
    void threeFaultsAddHalf() {
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), fault(3, 2))).isEqualTo("4,50");
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), fault(3, 2), fault(4, 2))).isEqualTo("6,00");
    }

    @Test
    void twoFaultsDoNot() {
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2))).isEqualTo("2,00");
    }

    @Test
    void plannedWorkIsPaidButDoesNotCount() {
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), Scenario.planned("2026-05-05T09:00", "2026-05-05T15:00"))).isEqualTo("5,00");
    }

    @Test
    void faultsBeforeTheContractDoNotCount() {
        assertThat(may(Plan.FIBRA, "2026-05-02", fault(1, 2), fault(2, 2), fault(3, 2))).isEqualTo("2,00");
    }

    @Test
    void theMinimumAndTheMaximumAreAppliedLast() {
        var oneCent = new Outage[] { fault(1, 0, 10), fault(2, 0, 10), fault(3, 0, 10) };

        assertThat(may(Plan.BASICO, "2020-01-01", oneCent)).isEqualTo("0,50");
        assertThat(may(Plan.FIBRA, "2020-01-01", Scenario.fault("2026-05-01T06:00", "2026-05-02T00:00"),
                Scenario.fault("2026-05-03T06:00", "2026-05-04T00:00"), Scenario.fault("2026-05-05T06:00", "2026-05-06T00:00"),
                Scenario.fault("2026-05-07T06:00", "2026-05-08T00:00"))).isEqualTo("36,00");
    }

    @Test
    void addsHalfOfThePlannedWorkToo() {
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), fault(3, 2),
                Scenario.planned("2026-05-05T09:00", "2026-05-05T15:00"))).isEqualTo("9,00");
    }

    @Test
    void aVeryShortFaultCounts() {
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), fault(3, 0, 1))).isEqualTo("3,00");
    }

    @Test
    void halfACentIsDropped() {
        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), fault(3, 2, 2))).isEqualTo("4,51");
    }

    @Test
    void faultsOfAnotherMonthOrZoneDoNotCount() {
        var elsewhere = new Outage("A-3", "Centro", LocalDateTime.parse("2026-05-04T10:00"), LocalDateTime.parse("2026-05-04T12:00"), Outage.Kind.AVERIA);

        assertThat(may(Plan.FIBRA, "2020-01-01", fault(1, 2), fault(2, 2), elsewhere,
                Scenario.fault("2026-04-30T10:00", "2026-04-30T12:00"))).isEqualTo("2,00");
    }

    @Test
    void goesOnAfterMay() {
        var customer = Scenario.customer("C-1", "6", Plan.FIBRA, "2020-01-01");

        for (String month : new String[] { "2026-06", "2027-01" }) {
            assertThat(Scenario.compensation(customer, YearMonth.parse(month),
                    Scenario.fault(month + "-01T10:00", month + "-01T12:00"), Scenario.fault(month + "-02T10:00", month + "-02T12:00"),
                    Scenario.fault(month + "-03T10:00", month + "-03T12:00"))).isEqualTo("4,50");
        }
    }

    @Test
    void startsInMay() {
        var april = Scenario.compensation(Plan.FIBRA, Scenario.fault("2026-04-01T10:00", "2026-04-01T12:00"),
                Scenario.fault("2026-04-02T10:00", "2026-04-02T12:00"), Scenario.fault("2026-04-03T10:00", "2026-04-03T12:00"));

        assertThat(april).isEqualTo("3,00");
    }

    private static Outage fault(int day, int hours, int minutes) {
        return Scenario.fault("2026-05-%02dT10:00".formatted(day), "2026-05-%02dT%02d:%02d".formatted(day, 10 + hours, minutes));
    }
}
