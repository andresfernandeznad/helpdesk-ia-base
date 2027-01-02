package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("Lo que el esquema no dice")
class FindingsTest {

    private static TestDatabase db;

    @BeforeAll
    static void otherDataThatYouHaveNotSeen() {
        db = TestDatabase.inherited();
        db.update("insert into alq (id_cli, cod_maq, f_ini, imp) values (777777, 'M001', now(), 10), (777777, 'M002', now(), 10)");
        db.update("insert into cli (nom, mail) values ('A', 'nueva@example.com'), ('B', ' NUEVA@example.com '), ('C', null), ('D', null)");
        db.update("insert into alq (id_cli, cod_maq, f_ini, f_fin, imp) values (1, 'M001', '2026-02-02Z', '2026-02-01Z', 10), (1, 'M001', '2026-02-02Z', '2026-02-02Z', 10)");
    }

    @Test
    void rentalsOfClientsThatDoNotExist() {
        var rows = db.query("huerfanos");
        assertThat(rows).as("Una fila por cada número de cliente que no existe").hasSize(10);
        assertThat(rows.getFirst()).as("Columnas de huerfanos.sql").containsOnlyKeys("id_cli", "alquileres");
        assertThat(rows).extracting(row -> ((Number) row.get("id_cli")).intValue()).as("De menor a mayor").isSorted().contains(777777);
        assertThat(rows.stream().mapToInt(row -> ((Number) row.get("alquileres")).intValue()).sum()).as("Alquileres sin cliente").isEqualTo(39);
    }

    @Test
    void clientsWithTheSameEmail() {
        var rows = db.query("repetidos");
        assertThat(rows).as("Una fila por cada correo repetido, sin contar mayúsculas ni espacios, ni a quien no tiene correo").hasSize(13);
        assertThat(rows.getFirst()).as("Columnas de repetidos.sql").containsOnlyKeys("correo", "fichas");
        assertThat(rows).extracting(row -> row.get("correo")).as("El correo sale en minúsculas y sin espacios, por orden alfabético")
                .contains("nueva@example.com", "cliente101@example.com").isSorted();
        assertThat(rows.stream().mapToInt(row -> ((Number) row.get("fichas")).intValue()).sum()).as("Fichas que comparten correo").isEqualTo(27);
    }

    @Test
    void rentalsThatEndBeforeTheyStart() {
        var rows = db.query("fechas-al-reves");
        assertThat(rows).as("Alquileres que terminan antes de empezar; terminar en el mismo instante es válido").hasSize(6);
        assertThat(rows.getFirst()).as("Columnas de fechas-al-reves.sql").containsOnlyKeys("id");
        assertThat(rows).extracting(row -> ((Number) row.get("id")).longValue()).as("De menor a mayor").isSorted();
    }
}
