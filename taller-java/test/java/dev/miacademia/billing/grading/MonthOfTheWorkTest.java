package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MonthOfTheWorkTest {

    @TempDir
    Path dir;

    private final TimeZone original = TimeZone.getDefault();

    @AfterEach
    void restoreZone() {
        TimeZone.setDefault(original);
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTC", "Europe/Madrid", "America/Bogota", "Asia/Tokyo"})
    void theMonthIsTheOneOfTheOfficeWhereverTheServerIs(String zone) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone(zone));
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;1;Centro;2026-03-31T21:30:00Z;60;NORMAL");
        closing.workLogs.add("P-2;1;Centro;2026-03-31T22:30:00Z;120;NORMAL");

        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;40,00");
        assertThat(closing.of("2026-04")).contains("1/Centro;Alfa;1;80,00");
    }

    @Test
    void winterHasOneHourLess() throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;1;Centro;2026-01-31T22:30:00Z;60;NORMAL");
        closing.workLogs.add("P-2;1;Centro;2026-01-31T23:30:00Z;120;NORMAL");

        assertThat(closing.of("2026-01")).contains("1/Centro;Alfa;1;40,00");
    }
}
