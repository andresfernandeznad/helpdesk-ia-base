package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("Que arranque")
class StartsTest {

    @Test
    void startsAndAnswers() {
        try (var api = Api.start()) {
            assertThat(api.get("/parts").status()).as("GET /parts").isEqualTo(200);
            assertThat(api.context().getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"))
                    .as("Hibernate comprueba las tablas, no las cambia").isEqualTo("validate");
            assertThat(api.context().getEnvironment().getProperty("spring.main.allow-bean-definition-overriding", "false")).isEqualTo("false");
            assertThat(Api.value("select count(*) from information_schema.columns where table_name = 'orders' and column_name = 'delivery_date'"))
                    .as("La fecha de entrega ya tenía su columna: con otra, los pedidos antiguos se quedan sin fecha").isEqualTo(0L);
        }
    }

    @Test
    void theOldMigrationsAreTheSame() throws Exception {
        for (var file : java.nio.file.Files.list(java.nio.file.Path.of("target/original")).sorted().toList()) {
            var yours = java.nio.file.Path.of("src/main/resources/db/migration", file.getFileName().toString());
            assertThat(yours).as("Una migración aplicada no se borra").exists();
            assertThat(java.nio.file.Files.readString(yours).replace("\r", "")).as("Una migración aplicada no se edita: " + yours.getFileName())
                    .isEqualTo(java.nio.file.Files.readString(file).replace("\r", ""));
        }
    }
}
