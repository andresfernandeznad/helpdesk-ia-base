package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("El presupuesto que baja solo")
class QuoteTest {

    @Test
    void askingDoesNotChangeTheOrder() {
        try (var api = Api.start()) {
            Api.sql("insert into agreements values ('Talleres Ruiz', 10)");
            long id = Api.order("Talleres Ruiz", 1, Api.part("Q-1", 5), Api.part("Q-2", 5));

            for (int i = 1; i <= 3; i++) {
                var quote = api.get("/orders/" + id + "/quote").body();
                assertThat(quote.get("total").asDecimal()).as("Total, la vez número " + i).isEqualByComparingTo("20");
                assertThat(quote.get("discount").asInt()).isEqualTo(10);
                assertThat(quote.get("toPay").asDecimal()).as("A pagar, la vez número " + i).isEqualByComparingTo("18");
            }
            assertThat(api.get("/orders/" + id).body().get("total").asDecimal()).as("El total guardado").isEqualByComparingTo("20");

            long other = Api.order("Sin acuerdo", 1, Api.part("Q-3", 5));
            assertThat(api.get("/orders/" + other + "/quote").body().get("toPay").asDecimal()).as("Sin acuerdo no hay descuento").isEqualByComparingTo("10");
        }
    }
}
