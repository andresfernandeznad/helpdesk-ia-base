package dev.miacademia.helpdesk.assignment.grading;

import static org.assertj.core.api.Assertions.assertThat;

import dev.miacademia.helpdesk.assignment.ShiftPanel;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Part 2: the panel of the shift. */
@DisplayName("Panel del turno")
@Timeout(value = 120, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ShiftPanelTest extends Scenario {

    private static final Instant NINE = Instant.parse("2027-03-01T09:00:00Z");

    @Test
    void countsWhatEachOneHasFinished() {
        var panel = new ShiftPanel(Duration.ofHours(1));
        panel.finished("t1", NINE);
        panel.finished("t1", NINE.plusSeconds(90));
        panel.finished("t2", NINE.plusSeconds(600));

        assertThat(panel.recent(NINE.plusSeconds(700))).isEqualTo(Map.of("t1", 2L, "t2", 1L));
    }

    @Test
    void whatLeavesTheWindowNoLongerCounts() {
        var panel = new ShiftPanel(Duration.ofHours(1));
        panel.finished("t1", NINE.plusSeconds(59));
        panel.finished("t2", NINE.plusSeconds(60));

        assertThat(panel.recent(NINE.plus(Duration.ofMinutes(59)).plusSeconds(59))).as("A las 9:59 entran los minutos de 9:00 a 9:59").isEqualTo(Map.of("t1", 1L, "t2", 1L));
        assertThat(panel.recent(NINE.plus(Duration.ofMinutes(60)))).as("A las 10:00, el minuto 9:00 ya no cuenta").isEqualTo(Map.of("t2", 1L));
        assertThat(panel.recent(NINE.plus(Duration.ofHours(30)))).as("Nadie aparece con cero").isEmpty();
    }

    @Test
    void whatArrivesLateCountsInItsMinuteAndWhatArrivesTooLateDoesNot() {
        var panel = new ShiftPanel(Duration.ofMinutes(10));
        panel.finished("t1", NINE.plus(Duration.ofMinutes(20)));
        panel.finished("t2", NINE.plus(Duration.ofMinutes(15)));
        panel.finished("t3", NINE);

        assertThat(panel.recent(NINE.plus(Duration.ofMinutes(20)))).isEqualTo(Map.of("t1", 1L, "t2", 1L));
    }

    @Test
    void whatIsAfterTheInstantAskedForDoesNotCount() {
        var panel = new ShiftPanel(Duration.ofHours(1));
        panel.finished("t1", NINE.plus(Duration.ofMinutes(2)));
        panel.finished("t1", NINE.plus(Duration.ofMinutes(10)));

        assertThat(panel.recent(NINE.plus(Duration.ofMinutes(5)))).as("A las 9:05, lo de las 9:10 no cuenta").isEqualTo(Map.of("t1", 1L));
    }

    @Test
    void nothingIsLostWithManyThreads() throws Exception {
        for (int round = 0; round < 20; round++) {
            var panel = new ShiftPanel(Duration.ofHours(1));
            atOnce(IntStream.range(0, 32).<Callable<Void>>mapToObj(thread -> () -> {
                for (int i = 0; i < 2_000; i++) panel.finished("t" + i % 3, NINE.plusSeconds(i % 1_800));
                return null;
            }).toList());

            assertThat(panel.recent(NINE.plusSeconds(1_800)).values().stream().mapToLong(Long::longValue).sum())
                    .as("32 hilos con 2.000 avisos cada uno").isEqualTo(64_000);
        }
    }

    @Test
    void itCanBeReadWhileOthersWrite() throws Exception {
        var panel = new ShiftPanel(Duration.ofMinutes(5));
        var writing = new AtomicBoolean(true);
        var problems = new ConcurrentLinkedQueue<Throwable>();
        var writers = IntStream.range(0, 4).mapToObj(thread -> Thread.ofPlatform().uncaughtExceptionHandler((t, e) -> problems.add(e)).start(() -> {
            for (int i = 0; writing.get(); i++) panel.finished("t" + i % 50, NINE.plusSeconds(i % 100_000));
        })).toList();
        try {
            long end = System.nanoTime() + Duration.ofSeconds(1).toNanos();
            for (int i = 0; System.nanoTime() < end; i++) panel.recent(NINE.plusSeconds(i % 100_000));
        } finally {
            writing.set(false);
            for (var writer : writers) writer.join();
        }
        assertThat(problems).as("Errores en los hilos que apuntaban").isEmpty();
    }

    /** Another JVM, with little memory: two years with a ticket every 30 seconds, and then two million in one hour. */
    @Test
    void theMemoryDoesNotGrow() throws Exception {
        var java = ProcessHandle.current().info().command().orElse("java");
        var process = new ProcessBuilder(java, "-Xmx24m", "-XX:+UseSerialGC", "-cp", System.getProperty("java.class.path"), YearsOfWork.class.getName())
                .redirectErrorStream(true).start();
        var output = new String(process.getInputStream().readAllBytes());

        assertThat(process.waitFor(100, TimeUnit.SECONDS)).isTrue();
        assertThat(output).as("Salida de una JVM con 24 MB de memoria").contains("recent=119", "busy=2000119").doesNotContain("OutOfMemoryError");
    }

    static class YearsOfWork {
        public static void main(String[] args) {
            var panel = new ShiftPanel(Duration.ofHours(1));
            var at = NINE;
            for (int i = 0; i < 2_000_000; i++) {
                at = at.plusSeconds(30);
                panel.finished("t" + i % 4, at);
            }
            // One in the last minute, which has just begun, and two in each of the other 59
            System.out.println("recent=" + panel.recent(at).values().stream().mapToLong(Long::longValue).sum());

            for (int i = 0; i < 2_000_000; i++) panel.finished("t" + i % 4, at.minusSeconds(i % 1_800));
            System.out.println("busy=" + panel.recent(at).values().stream().mapToLong(Long::longValue).sum());
        }
    }
}
