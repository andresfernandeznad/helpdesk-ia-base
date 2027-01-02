package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("A las nueve se cuelga")
class BusyMorningTest {

    private static Api api;

    @BeforeAll
    static void start() {
        api = Api.start();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    @Test
    void theRestOfTheApiAnswersWhileManyConfirm() throws Exception {
        int people = 25;
        var ids = IntStream.range(0, people).mapToLong(i -> Api.order("Cliente " + i, 1, Api.part("M-" + i, 5))).toArray();
        long orderToSee = Api.order("Mirón", 1, Api.part("M-X", 5));
        api.warehouseDelay = 2_000;
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var answers = new ArrayList<java.util.concurrent.Future<Integer>>();
            for (long id : ids) answers.add(pool.submit(() -> api.post("/orders/" + id + "/confirm", null).status()));
            Thread.sleep(700);

            long start = System.nanoTime();
            assertThat(api.get("/orders/" + orderToSee).status()).isEqualTo(200);
            assertThat(api.get("/parts").status()).isEqualTo(200);
            long took = (System.nanoTime() - start) / 1_000_000;

            for (var answer : answers) assertThat(answer.get()).as("Confirmar, con la nave lenta").isEqualTo(200);
            assertThat(took).as("Milisegundos que espera quien solo consulta mientras 25 personas confirman").isLessThan(900);
        } finally {
            api.warehouseDelay = 0;
        }
    }

    @Test
    void noMoreConnectionsThanBefore() {
        var source = api.context().getBeanFactory().getBeanProvider(javax.sql.DataSource.class).getObject();
        try {
            assertThat(source.unwrap(com.zaxxer.hikari.HikariDataSource.class).getMaximumPoolSize()).as("Conexiones del grupo: son las mismas que antes")
                    .isLessThanOrEqualTo(10);
        } catch (java.sql.SQLException e) {
            throw new AssertionError(e);
        }
    }
}
