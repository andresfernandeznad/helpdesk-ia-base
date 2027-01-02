package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("La nave solo prepara lo confirmado")
class WarehouseNoticeTest {

    private static Api api;

    @BeforeAll
    static void start() {
        api = Api.start();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    @BeforeEach
    void quiet() {
        api.boxes.clear();
        api.warehouseStatus = 202;
        api.warehouseDelay = 0;
    }

    @Test
    void aConfirmedOrderIsPreparedOnce() throws Exception {
        long id = Api.order("Flota Sur", 1, Api.part("N-1", 5));

        var answer = api.post("/orders/" + id + "/confirm", null);

        assertThat(answer.status()).isEqualTo(200);
        assertThat(answer.body().get("status").asString()).isEqualTo("CONFIRMED");
        assertThat(notified(id)).as("warehouse_notified_at de un pedido que la nave ha aceptado").isTrue();
        assertThat(api.boxes).as("Avisos a la nave").hasSize(1).first().asString().contains(String.valueOf(id));
        assertThat(Api.value("select stock from parts where code = 'N-1'")).isEqualTo(4);
    }

    @Test
    void withoutStockNobodyPreparesAnything() throws Exception {
        long id = Api.order("Flota Sur", 1, Api.part("N-2", 5), Api.part("N-3", 0));

        assertThat(api.post("/orders/" + id + "/confirm", null).status()).as("Confirmar sin existencias").isEqualTo(409);

        Thread.sleep(500);
        assertThat(api.boxes).as("Avisos a la nave de un pedido que no se ha confirmado").isEmpty();
        assertThat(Api.value("select stock from parts where code = 'N-2'")).as("Existencias de la otra pieza: las de antes").isEqualTo(5);
        assertThat(Api.value("select status from orders where id = ?", id)).isEqualTo("PENDING");
    }

    @Test
    void anOrderThatFailsAtTheLastMoment() throws Exception {
        long id = Api.order("Flota Sur", 1, Api.part("N-4", 5));
        // Something that the code cannot know: the database rejects it when it is written
        Api.sql("create function no_more() returns trigger language plpgsql as 'begin raise exception ''cerrado''; end'");
        Api.sql("create constraint trigger closed after update on orders deferrable initially deferred for each row execute function no_more()");
        try {
            assertThat(api.post("/orders/" + id + "/confirm", null).status()).as("Un pedido que la base rechaza al confirmar la transacción").isGreaterThanOrEqualTo(400);
            Thread.sleep(500);
            assertThat(api.boxes).as("Avisos a la nave de un pedido que se ha deshecho").isEmpty();
        } finally {
            Api.sql("drop trigger closed on orders");
            Api.sql("drop function no_more");
        }
    }

    @Test
    void ifTheWarehouseFailsTheOrderIsStillConfirmed() throws Exception {
        long id = Api.order("Flota Sur", 1, Api.part("N-5", 5));
        api.warehouseStatus = 500;

        assertThat(api.post("/orders/" + id + "/confirm", null).status()).as("Confirmar cuando la nave da error").isEqualTo(200);

        Thread.sleep(500);
        assertThat(Api.value("select status from orders where id = ?", id)).isEqualTo("CONFIRMED");
        assertThat(Api.value("select warehouse_notified_at from orders where id = ?", id)).as("warehouse_notified_at cuando la nave no lo ha aceptado").isNull();
    }

    @Test
    void ifTheWarehouseNeverAnswersNobodyWaitsForever() {
        long id = Api.order("Flota Sur", 1, Api.part("N-6", 5));
        api.warehouseDelay = 12_000;
        long start = System.nanoTime();

        assertThat(api.post("/orders/" + id + "/confirm", null).status()).as("Confirmar cuando la nave no contesta").isEqualTo(200);

        assertThat((System.nanoTime() - start) / 1_000_000).as("Milisegundos que tarda en responder si la nave no contesta").isLessThan(5_000);
    }

    /** You may notify before or after answering: it waits a little. */
    private static boolean notified(long id) throws InterruptedException {
        for (int i = 0; i < 30; i++) {
            if (Api.value("select warehouse_notified_at from orders where id = ?", id) != null) return true;
            Thread.sleep(100);
        }
        return false;
    }
}
