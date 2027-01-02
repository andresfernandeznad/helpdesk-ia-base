package dev.miacademia.taller.datos.correccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.miacademia.taller.datos.TestDatabase;
import dev.miacademia.taller.datos.TestDatabase.DatabaseError;
import java.util.*;
import org.junit.jupiter.api.*;

@DisplayName("Permisos justos")
class PermissionsTest {

    private static final String DENIED = "42501";
    private static TestDatabase db;

    @BeforeAll
    static void grantTwice() {
        db = TestDatabase.inherited().migrateTo("latest");
        for (var role : List.of("alquiler_app", "alquiler_lectura")) {
            if (db.update("select 1 from pg_roles where rolname = ?", role).isEmpty()) db.update("create role " + role);
            db.update("alter role " + role + " login password 'solo-en-la-correccion'");
        }
        db.run(java.nio.file.Path.of("permisos.sql"));
        db.run(java.nio.file.Path.of("permisos.sql"));
        db.update("create table tarifas_nuevas (id int generated always as identity primary key, nom text)");
    }

    @Test
    void theApplicationDoesItsWork() {
        assertThat(app("insert into cli (nom) values ('Nueva')")).as("Dar de alta un cliente").isEqualTo("ok");
        assertThat(app("update cli set tel = '1' where false")).as("Cambiar un cliente").isEqualTo("ok");
        assertThat(app("insert into maq (cod, descr, fam, precio_dia, ubi) values ('Z1', 'x', 'x', 1, 1)")).as("Dar de alta una máquina").isEqualTo("ok");
        assertThat(app("update maq set precio_dia = 1 where false")).as("Cambiar una máquina").isEqualTo("ok");
        assertThat(app("insert into stock (id_sede, cod_maq, uds) values (3, 'M001', 1)")).as("Dar de alta existencias").isEqualTo("ok");
        assertThat(app("update stock set uds = 1 where false")).as("Cambiar existencias").isEqualTo("ok");
        assertThat(app("insert into alq (id_cli, cod_maq, f_ini, imp) values (1, 'M001', now(), 9)")).as("Dar de alta un alquiler").isEqualTo("ok");
        assertThat(app("update alq set f_fin = now() where id = 299999")).as("Cerrar un alquiler").isEqualTo("ok");
        assertThat(app("insert into pag (id_alq, imp, medio) values (299999, 500, 'tarjeta')")).as("Apuntar un pago, que cierra el alquiler").isEqualTo("ok");
        assertThat(app("select * from v_abiertos limit 1")).as("La pantalla del mostrador").isEqualTo("ok");
        assertThat(app("select traspasar('M001', 1, 2, 1)")).as("Un traspaso").isEqualTo("ok");
        assertThat(app("select * from sede, maq limit 1")).as("Sedes y catálogo").isEqualTo("ok");
    }

    @Test
    void theApplicationCannotDoMore() {
        for (var table : List.of("cli", "alq", "pag", "stock", "maq", "sede")) {
            assertThat(app("delete from " + table + " where false")).as("Borrar filas de " + table).isEqualTo(DENIED);
            assertThat(app("truncate " + table + " cascade")).as("Vaciar " + table).isEqualTo(DENIED);
        }
        assertThat(app("update pag set imp = 0 where false")).as("Cambiar un pago").isEqualTo(DENIED);
        assertThat(app("update sede set nom = 'x' where false")).as("Cambiar una sede").isEqualTo(DENIED);
        assertThat(app("insert into sede values (9, 'x')")).as("Dar de alta una sede").isEqualTo(DENIED);
        assertThat(app("update flyway_schema_history set success = true where false")).as("Cambiar el historial de Flyway").isEqualTo(DENIED);
        assertThat(app("drop table stock")).as("Borrar una tabla").isEqualTo(DENIED);
        assertThat(app("create table trastos (id int)")).as("Crear una tabla").isEqualTo(DENIED);
        assertThat(app("alter table cli add column x int")).as("Cambiar una tabla").isEqualTo(DENIED);
        assertThat(app("insert into flyway_schema_history (installed_rank, description, type, script, installed_by, execution_time, success) values (99, 'x', 'SQL', 'x', 'x', 0, true)"))
                .as("Escribir en el historial de Flyway").isEqualTo(DENIED);
    }

    @Test
    void theReportsOnlyRead() {
        assertThat(as("alquiler_lectura", "select count(*) from alq join cli using (id_cli) join pag on id_alq = alq.id where false")).as("Leer").isEqualTo("ok");
        assertThat(as("alquiler_lectura", "select * from v_abiertos limit 1")).as("Leer la vista").isEqualTo("ok");
        for (var sql : List.of("insert into cli (nom) values ('x')", "update stock set uds = 0 where false", "delete from pag where false", "create table trastos (id int)")) {
            assertThat(as("alquiler_lectura", sql)).as(sql).isEqualTo(DENIED);
        }
    }

    @Test
    void theNextTableAlsoWorks() {
        assertThat(app("insert into tarifas_nuevas (nom) values ('x')")).as("La aplicación, en una tabla de la próxima migración").isEqualTo("ok");
        assertThat(app("select * from tarifas_nuevas")).as("La aplicación, en una tabla de la próxima migración").isEqualTo("ok");
        assertThat(app("delete from tarifas_nuevas")).as("Borrar en una tabla de la próxima migración").isEqualTo(DENIED);
        assertThat(as("alquiler_lectura", "select * from tarifas_nuevas")).as("Los informes, en una tabla de la próxima migración").isEqualTo("ok");
    }

    private static String app(String sql) {
        return as("alquiler_app", sql);
    }

    private static String as(String role, String sql) {
        try (var connection = db.connectAs(role, "solo-en-la-correccion"); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute(sql);
            return "ok";
        } catch (java.sql.SQLException e) {
            return e.getSQLState();
        }
    }
}
