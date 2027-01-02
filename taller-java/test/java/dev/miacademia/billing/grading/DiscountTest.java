package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DiscountTest {

    @TempDir
    Path dir;

    @ParameterizedTest
    @ValueSource(ints = {1, 127, 128, 203, 50_000})
    void everyClientGetsTheirDiscount(int id) throws Exception {
        var closing = new Closing(dir);
        closing.clients.add(id + ";Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;" + id + ";Centro;2026-03-02T08:00:00Z;60;NORMAL");
        closing.discounts.add(id + ";10");

        assertThat(closing.of("2026-03")).contains(id + "/Centro;Alfa;1;36,00");
    }

    @Test
    void nobodyGetsTheDiscountOfAnother() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("203;Centro;Alfa;BASICO");
        closing.workLogs.add("P-1;203;Centro;2026-03-02T08:00:00Z;60;NORMAL");
        closing.discounts.add("204;10");

        assertThat(closing.of("2026-03")).contains("203/Centro;Alfa;1;40,00");
    }
}
