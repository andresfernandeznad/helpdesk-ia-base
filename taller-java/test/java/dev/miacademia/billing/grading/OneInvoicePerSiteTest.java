package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OneInvoicePerSiteTest {

    @TempDir
    Path dir;

    @Test
    void joinsTheWorkOfEachSite() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.clients.add("1;Puerto;Alfa;BASICO");
        closing.workLogs.add("P-1;1;Centro;2026-03-02T08:00:00Z;60;NORMAL");
        closing.workLogs.add("P-2;1;Puerto;2026-03-02T10:00:00Z;60;NORMAL");
        closing.workLogs.add("P-3;1;Centro;2026-03-03T08:00:00Z;30;NORMAL");

        assertThat(closing.of("2026-03")).containsExactly(
                "FACTURAS 2026-03", "1/Centro;Alfa;2;60,00", "1/Puerto;Alfa;1;40,00", "TOTAL;100,00");
    }
}
