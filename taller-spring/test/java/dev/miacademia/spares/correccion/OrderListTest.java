package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("El listado que tarda")
class OrderListTest {

    private static Api api;
    private static long[] parts;

    @BeforeAll
    static void manyOrders() {
        api = Api.start();
        parts = IntStream.range(0, 30).mapToLong(i -> Api.part("L-" + i, 100)).toArray();
        for (int i = 0; i < 60; i++) Api.order("Cliente " + i, 60 - i, parts[i % 30], parts[(i + 1) % 30], parts[(i + 2) % 30]);
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    @Test
    void theNumberOfQueriesDoesNotGrowWithTheOrders() {
        int few = statements("/orders?size=5");
        int many = statements("/orders?size=50");

        assertThat(many).as("Consultas para 50 pedidos (para 5 han sido %d)", few).isLessThanOrEqualTo(Math.min(few + 1, 5));
    }

    @Test
    void sameAnswerAsBefore() {
        var page = api.get("/orders?size=5").body();

        assertThat(page.get("hasNext").asBoolean()).isTrue();
        assertThat(page.get("items").valueStream().map(item -> item.get("customer").asString()))
                .as("Los más recientes primero").containsExactly("Cliente 59", "Cliente 58", "Cliente 57", "Cliente 56", "Cliente 55");
        assertThat(page.get("items").get(0).get("parts").valueStream().map(part -> part.asString()))
                .as("Las piezas de un pedido").containsExactlyInAnyOrder("Pieza L-29", "Pieza L-0", "Pieza L-1");
        var last = api.get("/orders?size=50&page=1").body();
        assertThat(last.get("items").size()).as("Pedidos de la segunda página").isEqualTo(10);
        assertThat(last.get("hasNext").asBoolean()).isFalse();
    }

    @Test
    void findingTheLinesOfAnOrderDoesNotReadThemAll() {
        Api.sql("insert into orders (customer, status, created_at) select 'Viejo', 'CONFIRMED', now() from generate_series(1, 2000)");
        Api.sql("insert into order_lines (order_id, part_id, quantity, price) select id, ?, 1, 10 from orders, generate_series(1, 19) where customer = 'Viejo'", parts[0]);
        Api.sql("analyze order_lines");
        long one = (Long) Api.value("select max(id) from orders where customer = 'Viejo'");
        var plan = Api.sql("explain (analyze, buffers, format text) select * from order_lines where order_id = " + one).stream()
                .map(row -> row.values().iterator().next().toString()).collect(Collectors.joining("\n"));
        assertThat(plan).as("Buscar las líneas de un pedido entre 38.000 recorre la tabla entera").doesNotContain("Seq Scan");
    }

    private static int statements(String path) {
        StatementCounter.reset();
        assertThat(api.get(path).status()).as("GET " + path).isEqualTo(200);
        return StatementCounter.count();
    }
}
