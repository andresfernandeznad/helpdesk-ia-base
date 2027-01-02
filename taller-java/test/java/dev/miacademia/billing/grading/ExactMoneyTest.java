package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExactMoneyTest {

    @TempDir
    Path dir;

    @Test
    void roundsOnlyTheTotalOfTheInvoice() throws Exception {
        assertThat(totalOf("40,00", 20, 20, 20)).isEqualTo("40,00");
        assertThat(totalOf("41,00", 20, 20, 20)).isEqualTo("41,00");
    }

    @Test
    void halfACentGoesUp() throws Exception {
        // 1.005 is not exact as a double: it rounds down
        assertThat(totalOf("1,005", 60)).isEqualTo("1,01");
        assertThat(totalOf("0,145", 60)).isEqualTo("0,15");
        assertThat(totalOf("0,125", 60)).isEqualTo("0,13");
    }

    @Test
    void roundsAfterTheDiscount() throws Exception {
        var closing = closing("0,11", 30);
        closing.discounts.add("1;10");
        // 0.055 less 10 % = 0.0495; rounding before the discount gives 0.06 and then 0.05
        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;0,05");
        closing = closing("0,31", 30);
        closing.discounts.add("1;10");
        // 0.155 less 10 % = 0.1395; rounding before the discount gives 0.16 and then 0.144
        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;0,14");
        closing = closing("0,49", 30);
        closing.discounts.add("1;30");
        // 0.245 less 30 % = 0.1715; rounding before the discount gives 0.25 and then 0.175
        assertThat(closing.of("2026-03")).contains("1/Centro;Alfa;1;0,17");
    }

    private String totalOf(String price, int... minutes) throws Exception {
        var line = closing(price, minutes).of("2026-03").get(1);
        return line.substring(line.lastIndexOf(';') + 1);
    }

    private Closing closing(String price, int... minutes) {
        var closing = new Closing(dir);
        closing.clients.add("1;Centro;Alfa;BASICO");
        closing.rates.set(1, "NORMAL;BASICO;" + price);
        for (int i = 0; i < minutes.length; i++) {
            closing.workLogs.add("P-%d;1;Centro;2026-03-02T08:00:00Z;%d;NORMAL".formatted(i, minutes[i]));
        }
        return closing;
    }
}
