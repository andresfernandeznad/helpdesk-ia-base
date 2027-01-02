package dev.miacademia.billing.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.miacademia.billing.Main;
import java.nio.charset.Charset;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileErrorsTest {

    @TempDir
    Path dir;

    @Test
    void readsFilesFromTheOldTablets() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("58;Almería;Talleres Vega;BASICO");
        closing.workLogs.add("P-1;58;Almería;2026-04-07T08:00:00Z;60;NORMAL");
        closing.workLogsCharset = Charset.forName("windows-1252");

        assertThat(closing.of("2026-04")).contains("58/Almería;Talleres Vega;1;40,00");
    }

    @Test
    void stillReadsUtf8() throws Exception {
        var closing = new Closing(dir);
        closing.clients.add("58;Almería;Talleres Vega;BASICO");
        closing.workLogs.add("P-1;58;Almería;2026-04-07T08:00:00Z;60;NORMAL");

        assertThat(closing.of("2026-04")).contains("58/Almería;Talleres Vega;1;40,00");
    }

    @Test
    void aMissingFileIsNamedAndKeepsTheCause() {
        assertThatThrownBy(() -> Main.main(new String[] {"no-existe.csv", "no-existe.csv", "no-existe.csv", "no-existe.csv", "2026-03"}))
                .hasMessageContaining("no-existe.csv")
                .hasRootCauseInstanceOf(NoSuchFileException.class);
    }
}
