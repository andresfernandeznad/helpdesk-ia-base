package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MissingRateTest {

    @TempDir
    Path dir;

    @Test
    void workWithoutRateIsListedAndTheRestIsBilled() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;60;FESTIVO");
        closing.workLogs.add("P-2;1;Centro;2026-03-03T08:00:00Z;60;NORMAL");

        assertThat(closing.of("2026-03")).containsExactly(
                "FACTURAS 2026-03", "1/Centro;Alfa;1;40,00", "TOTAL;40,00", "SIN FACTURAR", "P-1;sin tarifa: FESTIVO/BASICO");
    }

    @Test
    void aClientWithOnlyUnbilledWorkGetsNoInvoice() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;60;FESTIVO");

        assertThat(closing.of("2026-03")).containsExactly(
                "FACTURAS 2026-03", "TOTAL;0,00", "SIN FACTURAR", "P-1;sin tarifa: FESTIVO/BASICO");
    }
}
