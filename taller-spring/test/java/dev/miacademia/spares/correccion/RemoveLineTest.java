package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("La línea que vuelve")
class RemoveLineTest {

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
    void theLineGoesAway() {
        long id = Api.order("Flota Sur", 1, Api.part("R-1", 5), Api.part("R-2", 5));
        long line = (Long) Api.value("select min(id) from order_lines where order_id = ?", id);

        assertThat(api.delete("/orders/" + id + "/lines/" + line).status()).isEqualTo(204);

        var order = api.get("/orders/" + id).body();
        assertThat(order.get("lines").valueStream().map(item -> item.get("part").asString())).as("Líneas después de quitar la de R-1").containsExactly("R-2");
        assertThat(order.get("total").asDecimal()).as("Total después de quitarla").isEqualByComparingTo("10");
        assertThat(Api.value("select count(*) from order_lines where id = ?", line)).as("Filas de esa línea en la base de datos").isEqualTo(0L);
        assertThat(Api.value("select count(*) from parts where code = 'R-1'")).as("La pieza sigue en el catálogo").isEqualTo(1L);
    }

    @Test
    void notFromAConfirmedOrder() {
        long id = Api.order("Flota Sur", 1, Api.part("R-3", 5));
        assertThat(api.post("/orders/" + id + "/confirm", null).status()).isEqualTo(200);
        long line = (Long) Api.value("select min(id) from order_lines where order_id = ?", id);

        assertThat(api.delete("/orders/" + id + "/lines/" + line).status()).as("Quitar una línea de un pedido confirmado").isEqualTo(409);
        assertThat(Api.value("select count(*) from order_lines where order_id = ?", id)).isEqualTo(1L);
    }
}
