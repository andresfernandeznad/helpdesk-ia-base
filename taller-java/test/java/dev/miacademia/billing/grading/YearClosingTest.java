package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YearClosingTest {

    @TempDir
    Path dir;

    @Test
    void aWholeYearTakesSeconds() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        for (int i = 0; i < 150_000; i++) {
            closing.workLogs.add("P-%07d;1;Centro;2026-%02d-10T08:00:00Z;30;NORMAL".formatted(i, 1 + i % 12));
        }
        var lines = Assertions.assertTimeoutPreemptively(Duration.ofSeconds(12), () -> closing.of("2026-03"));

        assertThat(lines).contains("1/Centro;Alfa;12500;250000,00");
    }

    @Test
    void aRepeatedWorkIsBilledOnce() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;60;NORMAL");
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;60;NORMAL");

        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;40,00");
    }
}
