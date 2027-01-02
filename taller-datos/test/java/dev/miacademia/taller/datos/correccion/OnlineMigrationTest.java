package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("Cambia la tabla sin parar el mostrador")
class OnlineMigrationTest {

    private static final int ATTEMPTS = 20;
    private static final long LIMIT = 1_500;

    private static TestDatabase db;
    private static List<Map<String, Object>> reversed;
    private static final Queue<String> errors = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static volatile long slowest;
    private static volatile boolean working = true;
    private static Throwable lastFailure;

    @BeforeAll
    static void migrateWhileTheCounterWorks() throws Exception {
        db = TestDatabase.inherited().migrateTo("9");
        reversed = db.update("select id, f_ini, f_fin from alq where f_fin < f_ini order by id");
        var insert = "insert into alq (id_cli, cod_maq, f_ini, est, imp) values (1 + floor(random() * 90)::int, 'M150', now(), 'A', 25)";
        var correct = "update alq set imp = imp where id = (select 1 + floor(random() * 40000)::int * 7)";
        var threads = List.of(Thread.ofPlatform().start(() -> write(insert)), Thread.ofPlatform().start(() -> write(correct)),
                Thread.ofPlatform().start(() -> write(correct)), Thread.ofPlatform().start(OnlineMigrationTest::report));
        try {
            Thread.sleep(500);
            lastFailure = null;
            for (int i = 0; i < ATTEMPTS; i++) {
                lastFailure = catchThrowable(() -> db.migrateTo("19"));
                // Only giving up on a lock deserves another attempt
                if (lastFailure == null || !lastFailure.toString().contains("55P03") && !lastFailure.toString().contains("lock timeout")) break;
                Thread.sleep(700);
            }
        } finally {
            working = false;
            for (var thread : threads) thread.join();
        }
    }

    private static void write(String sql) {
        try (var connection = db.connect(); var statement = connection.createStatement()) {
            while (working) {
                long start = System.nanoTime();
                try {
                    statement.execute(sql);
                } catch (java.sql.SQLException e) {
                    errors.add(e.getMessage().lines().findFirst().orElse(""));
                }
                long took = (System.nanoTime() - start) / 1_000_000;
                synchronized (OnlineMigrationTest.class) {
                    slowest = Math.max(slowest, took);
                }
                Thread.sleep(20);
            }
        } catch (Exception e) {
            errors.add(e.toString());
        }
    }

    /** A report that keeps the table open for three seconds, rests for one and starts again. */
    private static void report() {
        try (var connection = db.connect(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            while (working) {
                statement.execute("select count(*) from alq where id < 100");
                for (int i = 0; i < 30 && working; i++) Thread.sleep(100);
                connection.commit();
                Thread.sleep(1_000);
            }
        } catch (Exception e) {
            errors.add(e.toString());
        }
    }

    private static void finished() {
        assertThat(lastFailure == null ? null : lastFailure.getMessage()).as("Las migraciones V10 a V19 no han terminado").isNull();
        assertThat(db.update("select 1 from information_schema.columns where table_name = 'alq' and column_name = 'id_sede'"))
                .as("Falta la columna alq.id_sede en las migraciones V10 a V19").isNotEmpty();
    }

    @Test
    void noWriteFails() {
        finished();
        assertThat(errors.stream().distinct().limit(3).toList()).as("Escrituras de la aplicación que han fallado").isEmpty();
    }

    @Test
    void noWriteWaitsTooLong() {
        finished();
        assertThat(slowest).as("Milisegundos que ha esperado la escritura más lenta").isLessThan(LIMIT);
    }

    @Test
    void theRuleCoversOldAndNewRows() {
        finished();
        assertThat(db.update("select conname from pg_constraint where not convalidated")).as("Restricciones sin validar").isEmpty();
        assertThat(catchThrowable(() -> db.update("insert into alq (id_cli, cod_maq, f_ini, f_fin, imp) values (1, 'M001', '2026-02-02Z', '2026-02-01Z', 1)")))
                .as("Un alquiler que termina antes de empezar").isInstanceOfSatisfying(DatabaseError.class, e -> assertThat(e.state()).isEqualTo("23514"));
        db.update("insert into alq (id_cli, cod_maq, f_ini, f_fin, imp) values (1, 'M001', '2026-02-02Z', '2026-02-02Z', 1), (1, 'M001', '2026-02-02Z', null, 1)");
    }

    @Test
    void theReversedDatesAreSwapped() {
        finished();
        for (var row : reversed) {
            assertThat(db.update("select f_ini, f_fin from alq where id = ?", row.get("id"))).as("Fechas del alquiler " + row.get("id"))
                    .containsExactly(Map.of("f_ini", row.get("f_fin"), "f_fin", row.get("f_ini")));
        }
    }

    @Test
    void everyOldRentalHasTheBranchOfItsMachine() {
        finished();
        assertThat(db.update("select count(*) as n from alq a join maq m on m.cod = a.cod_maq where a.id <= 300050 and a.id_sede is distinct from m.ubi").getFirst().get("n"))
                .as("Alquileres cuya sede no es la de su máquina").isEqualTo(0L);
        assertThat(db.update("select is_nullable from information_schema.columns where table_name = 'alq' and column_name = 'id_sede'"))
                .as("La columna id_sede admite nulos").containsExactly(Map.of("is_nullable", "NO"));
        assertThat(catchThrowable(() -> db.update("insert into alq (id_cli, cod_maq, f_ini, imp, id_sede) values (1, 'M001', now(), 1, 99)")))
                .as("Una sede que no existe").isInstanceOfSatisfying(DatabaseError.class, e -> assertThat(e.state()).isEqualTo("23503"));
    }

    @Test
    void theApplicationOfTodayAndTheNextOneWork() {
        finished();
        assertThat(db.update("insert into alq (id_cli, cod_maq, f_ini, imp) values (1, 'M003', now(), 1) returning id_sede"))
                .as("La aplicación de hoy no manda la sede: se pone la de la máquina").containsExactly(Map.of("id_sede", 2));
        assertThat(db.update("insert into alq (id_cli, cod_maq, f_ini, imp, id_sede) values (1, 'M003', now(), 1, 3) returning id_sede"))
                .as("La próxima la manda: se respeta").containsExactly(Map.of("id_sede", 3));
    }
}
