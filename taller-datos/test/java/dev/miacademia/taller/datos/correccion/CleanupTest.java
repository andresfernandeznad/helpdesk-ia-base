package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("La migración que falla")
class CleanupTest {

    private static final String PERSON = "coalesce(lower(trim(c.mail)), 'ficha ' || a.id_cli)";

    private static TestDatabase db;
    private static List<Map<String, Object>> before;

    @BeforeAll
    static void migrateUpToFive() {
        db = TestDatabase.inherited();
        before = db.update("select a.id, a.cod_maq, a.f_ini, a.f_fin, a.est, a.imp, " + PERSON
                + " as persona from alq a left join cli c on c.id_cli = a.id_cli order by a.id");
        db.migrateTo("5");
    }

    @Test
    void theRulesAreInTheDatabase() {
        assertThat(state("insert into alq (id_cli, cod_maq, f_ini, imp) values (888888, 'M001', now(), 1)"))
                .as("Un alquiler de un cliente que no existe").isEqualTo("23503");
        assertThat(state("insert into cli (nom, mail) values ('Otra', ' CLIENTE5@example.com')"))
                .as("El mismo correo con mayúsculas y espacios").isEqualTo("23505");
        assertThat(db.update("select conname from pg_constraint where contype = 'f' and not convalidated"))
                .as("Claves foráneas sin validar").isEmpty();
    }

    @Test
    void noRentalIsLostAndEachOneKeepsItsPerson() {
        var after = db.update("select a.id, a.cod_maq, a.f_ini, a.f_fin, a.est, a.imp, " + PERSON
                + " as persona from alq a left join cli c on c.id_cli = a.id_cli order by a.id");
        assertThat(after.size()).as("Alquileres que quedan").isEqualTo(before.size());
        var changed = new ArrayList<String>();
        for (int i = 0; i < after.size() && changed.size() < 3; i++) {
            if (!after.get(i).equals(before.get(i))) changed.add("antes " + before.get(i) + ", ahora " + after.get(i));
        }
        assertThat(changed).as("Alquileres que han cambiado de datos o de persona").isEmpty();
        assertThat(db.update("select count(*) as n from pag").getFirst().get("n")).as("Pagos").isEqualTo(
                before.stream().filter(row -> row.get("est").equals("C")).count());
    }

    @Test
    void theOldestCardIsTheOneThatStays() {
        assertThat(db.update("select id_cli from cli where lower(trim(mail)) = 'cliente101@example.com'"))
                .as("De tres fichas con el mismo correo queda la más antigua").containsExactly(Map.of("id_cli", 101));
        assertThat(db.update("select count(*) as n from cli where id_cli <= 20000").getFirst().get("n"))
                .as("Las fichas que no estaban repetidas siguen todas").isEqualTo(20000L);
        assertThat(db.update("select count(*) as n from cli where mail is null and id_cli <= 20000").getFirst().get("n"))
                .as("Los clientes sin correo no son repetidos").isEqualTo(400L);
    }

    @Test
    void theMissingClientsHaveACardWithTheirNumber() {
        assertThat(db.update("select count(*) as n from cli where id_cli >= 90000 and nom = 'Ficha borrada' and mail is null and tel is null").getFirst().get("n"))
                .as("Fichas con el número que faltaba, el nombre «Ficha borrada» y sin correo ni teléfono").isEqualTo(9L);
    }

    @Test
    void newClientsStillFit() {
        var next = db.update("insert into cli (nom) values ('Nueva') returning id_cli").getFirst().get("id_cli");
        var highest = db.update("select max(id_cli) as n from cli where nom <> 'Nueva'").getFirst().get("n");
        assertThat((Integer) next).as("El número del próximo cliente, frente al más alto que ya existe: si es menor, un día chocará")
                .isGreaterThan((Integer) highest);
    }

    private static String state(String sql) {
        return catchThrowable(() -> db.update(sql)) instanceof DatabaseError error ? error.state() : "se ha aceptado";
    }
}
