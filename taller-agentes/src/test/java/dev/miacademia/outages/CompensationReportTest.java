package dev.miacademia.outages;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompensationReportTest {

    @Test
    void endsWithTheTotal() {
        assertThat(new CompensationReport().lines(List.of(), List.of(), YearMonth.of(2026, 4))).containsExactly("TOTAL;0,00");
    }
}
