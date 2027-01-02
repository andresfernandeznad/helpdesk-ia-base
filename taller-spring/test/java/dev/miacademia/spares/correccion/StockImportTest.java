package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("El fichero del camión")
class StockImportTest {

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
    void aGoodFileIsAdded() {
        Api.part("B-1", 5);
        Api.part("B-2", 0);

        var answer = api.postText("/stock/import", "B-1;10\nB-2; 3\nB-1;1\n");

        assertThat(answer.status()).isEqualTo(200);
        assertThat(answer.body().get("lines").asInt()).isEqualTo(3);
        assertThat(stock("B-1")).as("Unidades de B-1, que salía dos veces").isEqualTo(16);
        assertThat(stock("B-2")).isEqualTo(3);
    }

    @Test
    void anUnknownPartInTheMiddle() {
        Api.part("C-1", 5);
        Api.part("C-2", 5);

        var answer = api.postText("/stock/import", "C-1;10\nNO-EXISTE;1\nC-2;10");

        assertThat(answer.status()).as("Un fichero con una pieza que no existe").isEqualTo(422);
        assertThat(answer.body().get("line").asInt()).as("La línea que falla").isEqualTo(2);
        assertThat(List.of(stock("C-1"), stock("C-2"))).as("Existencias después de un fichero con error: las de antes").containsExactly(5, 5);
    }

    @Test
    void aBadNumberAtTheEnd() {
        Api.part("D-1", 5);

        var answer = api.postText("/stock/import", "D-1;10\nD-1;diez");

        assertThat(answer.status()).isEqualTo(422);
        assertThat(answer.body().get("line").asInt()).isEqualTo(2);
        assertThat(stock("D-1")).as("Existencias después de un fichero con error: las de antes").isEqualTo(5);
    }

    private static int stock(String code) {
        return (Integer) Api.value("select stock from parts where code = ?", code);
    }
}
