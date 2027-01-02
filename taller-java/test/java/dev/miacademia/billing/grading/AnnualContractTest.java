package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AnnualContractTest {

    @TempDir
    Path dir;

    private Closing closing;

    @BeforeEach
    void annualClient() {
        closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;ANUAL");
        closing.clients.add("1;Puerto;Alfa;ANUAL");
        closing.clients.add("2;Centro;Beta;BASICO");
        closing.rates.add("NORMAL;ANUAL;36,00");
        closing.rates.add("NOCTURNO;ANUAL;36,00");
    }

    @Test
    void theFirstTwoHoursAreFree() throws Exception {
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;90;NORMAL");
        closing.workLogs.add("P-2;1;Centro;2026-03-03T08:00:00Z;90;NORMAL");

        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;2;36,00");
    }

    @Test
    void anInvoiceCanBeZero() throws Exception {
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;120;NORMAL");

        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;0,00");
    }

    @Test
    void firstMeansByDateAndNotByOrderInTheFile() throws Exception {
        closing.workLogs.add("P-2;1;Centro;2026-03-20T22:00:00Z;60;NOCTURNO");
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;120;NORMAL");

        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;2;54,00");
    }

    @Test
    void eachSiteHasItsHoursAndTheRestPayAsAlways() throws Exception {
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;180;NORMAL");
        closing.workLogs.add("P-2;1;Puerto;2026-03-02T08:00:00Z;180;NORMAL");
        closing.workLogs.add("P-3;2;Centro;2026-03-02T08:00:00Z;60;NORMAL");

        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;36,00", "1/Puerto;Alfa;1;36,00", "2/Centro;Beta;1;40,00");
    }
}
