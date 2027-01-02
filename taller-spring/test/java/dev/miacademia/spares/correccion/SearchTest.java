package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("Buscar por lo que haga falta")
class SearchTest {

    private static Api api;

    @BeforeAll
    static void orders() {
        api = Api.start();
        long part = Api.part("S-1", 100);
        order("Talleres Ruiz", "2026-03-29T22:30:00Z", 50, part);
        order("Ruiz e Hijos", "2026-03-30T21:59:00Z", 20, part);
        order("Ruiz e Hijos", "2026-03-30T22:00:00Z", 90, part);
        order("Garaje 100%", "2026-03-30T10:00:00Z", 20, part);
        order("Garaje 1000", "2026-03-30T11:00:00Z", 30, part);
        Api.sql("update orders set status = 'CONFIRMED' where customer = 'Garaje 1000'");
    }

    private static void order(String customer, String at, int total, long part) {
        long id = Api.order(customer, 1, part);
        Api.sql("update orders set created_at = ?::timestamptz, total = ? where id = ?", at, total, id);
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    @Test
    void withoutFilters() {
        assertThat(find("")).as("Sin filtros: los pendientes, los más recientes primero").containsExactly("90", "20", "20", "50");
    }

    @Test
    void byPartOfTheNameOfTheCustomer() {
        assertThat(find("?customer=ruiz")).as("customer=ruiz").containsExactly("90", "20", "50");
        assertThat(find("?customer=100%25")).as("customer=100%, con el signo de verdad").containsExactly("20");
        assertThat(find("?customer=1000&status=CONFIRMED")).as("customer=1000&status=CONFIRMED").containsExactly("30");
    }

    @Test
    void byDaysOfMadrid() {
        assertThat(find("?from=2026-03-30")).as("from=2026-03-30").containsExactly("90", "20", "20", "50");
        assertThat(find("?to=2026-03-30")).as("to=2026-03-30, incluido ese día").containsExactly("20", "20", "50");
        assertThat(find("?from=2026-03-31")).as("from=2026-03-31").containsExactly("90");
        assertThat(find("?from=2026-03-30&to=2026-03-30&customer=hijos")).as("Tres filtros a la vez").containsExactly("20");
    }

    @Test
    void inTheOrderYouAskFor() {
        assertThat(find("?sort=createdAt")).as("sort=createdAt").containsExactly("50", "20", "20", "90");
        assertThat(find("?sort=-total")).as("sort=-total").containsExactly("90", "50", "20", "20");
        assertThat(find("?sort=total&size=2")).as("sort=total").containsExactly("20", "20");
        var first = ids("?sort=total&size=1");
        var second = ids("?sort=total&size=1&page=1");
        assertThat(first).as("Con dos totales iguales, la segunda página no repite el pedido de la primera").doesNotContainAnyElementsOf(second);
    }

    @Test
    void anythingElseIsABadRequest() {
        for (var query : List.of("?sort=customer", "?sort=lines.price", "?from=ayer", "?size=101", "?page=-1")) {
            assertThat(api.get("/orders" + query).status()).as("GET /orders" + query).isEqualTo(400);
        }
    }

    @Test
    void theSameFewQueries() {
        StatementCounter.reset();
        find("?customer=ruiz&from=2026-03-01&sort=total");
        assertThat(StatementCounter.count()).as("Consultas de una búsqueda").isLessThanOrEqualTo(5);
    }

    private static List<String> find(String query) {
        return items(query, "total").stream().map(total -> new java.math.BigDecimal(total).stripTrailingZeros().toPlainString()).toList();
    }

    private static List<String> ids(String query) {
        return items(query, "id");
    }

    private static List<String> items(String query, String field) {
        var answer = api.get("/orders" + query);
        assertThat(answer.status()).as("GET /orders" + query).isEqualTo(200);
        return answer.body().get("items").valueStream().map(item -> item.get(field).asString()).toList();
    }
}
