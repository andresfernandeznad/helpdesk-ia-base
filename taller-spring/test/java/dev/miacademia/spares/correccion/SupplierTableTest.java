package dev.miacademia.spares.correccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;

@DisplayName("El proveedor deja de ser un texto")
class SupplierTableTest {

    private static Api api;

    @BeforeAll
    static void yourMigrationsOnADatabaseWithData() {
        Api.emptyDatabase();
        var flyway = org.flywaydb.core.Flyway.configure().dataSource(Api.testDatabase(), "spares", "spares").locations("filesystem:target/original").load();
        flyway.migrate();
        for (var row : List.of(List.of("V-1", "Kestrel"), List.of("V-2", "KESTREL "), List.of("V-3", "Talleres Ría"), List.of("V-4", "kestrel"))) {
            Api.sql("insert into parts (code, name, supplier_name, price, stock) values (?, 'x', ?, 1, 1)", row.get(0), row.get(1));
        }
        api = Api.another();
    }

    @AfterAll
    static void stop() {
        api.close();
    }

    @Test
    void everyPartPointsToItsSupplier() {
        assertThat(Api.sql("select lower(trim(name)) as name from suppliers order by 1")).extracting(row -> row.get("name"))
                .as("Proveedores, sin repetir por mayúsculas ni espacios").startsWith("kestrel", "talleres ría").doesNotHaveDuplicates();
        assertThat(Api.sql("select p.code from parts p left join suppliers s on s.id = p.supplier_id where s.id is null or lower(trim(s.name)) <> lower(trim(p.supplier_name))"))
                .as("Piezas sin proveedor o con uno que no es el suyo").isEmpty();
        assertThat(Api.value("select count(*) from pg_constraint where contype = 'f' and conrelid = 'parts'::regclass and confrelid = 'suppliers'::regclass"))
                .as("Claves foráneas de parts a suppliers").isEqualTo(1L);
    }

    @Test
    void thePreviousVersionStillWorks() {
        Api.sql("insert into parts (code, name, supplier_name, price, stock) values ('V-9', 'x', 'Norte', 1, 1)");
        assertThat(Api.value("select supplier_name from parts where code = 'V-3'")).as("La versión anterior sigue leyendo supplier_name").isEqualTo("Talleres Ría");
        assertThat(api.get("/parts").status()).as("GET /parts con una pieza que ha creado la versión anterior").isEqualTo(200);
        Api.sql("delete from parts where code = 'V-9'");
    }

    @Test
    void newPartsHaveBoth() {
        var known = create("V-5", "kestrel");
        var added = create("V-6", "Componentes Oria");
        var again = create("V-7", " componentes oria");

        assertThat(known.get("supplierId").asLong()).as("supplierId de un proveedor que ya existía")
                .isEqualTo(Api.value("select supplier_id from parts where code = 'V-1'"));
        assertThat(added.get("supplierId").asLong()).as("supplierId de dos piezas del mismo proveedor nuevo").isEqualTo(again.get("supplierId").asLong());
        assertThat(added.get("supplier").asString()).as("La respuesta sigue llevando el nombre").isEqualTo("Componentes Oria");
        assertThat(Api.value("select supplier_name from parts where code = 'V-6'")).as("Para la versión anterior, supplier_name también se escribe").isEqualTo("Componentes Oria");
    }

    @Test
    void theSameNewSupplierAtTheSameTime() throws Exception {
        int people = 10;
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(people)) {
            var start = new java.util.concurrent.CyclicBarrier(people);
            var answers = IntStream.range(0, people).mapToObj(i -> pool.submit(() -> {
                start.await();
                return api.post("/parts", Map.of("code", "W-" + i, "name", "x", "supplier", i % 2 == 0 ? "Nuevo SA" : "NUEVO SA", "price", 1, "stock", 1)).status();
            })).toList();
            for (var answer : answers) assertThat(answer.get()).as("Dar de alta una pieza mientras otros usan el mismo proveedor nuevo").isEqualTo(201);
        }
        assertThat(Api.value("select count(*) from suppliers where lower(trim(name)) = 'nuevo sa'"))
                .as("Filas de un proveedor nuevo que dan de alta 10 personas a la vez").isEqualTo(1L);
    }

    @Test
    void theListHasBoth() {
        var part = api.get("/parts").body().valueStream().filter(item -> item.get("code").asString().equals("V-3")).findFirst().orElseThrow();
        assertThat(part.get("supplier").asString()).isEqualTo("Talleres Ría");
        assertThat(part.get("supplierId")).as("supplierId en GET /parts").isNotNull();
        assertThat(part.get("supplierId").asLong()).isEqualTo(Api.value("select supplier_id from parts where code = 'V-3'"));
    }

    private static tools.jackson.databind.JsonNode create(String code, String supplier) {
        var answer = api.post("/parts", Map.of("code", code, "name", "x", "supplier", supplier, "price", 1, "stock", 1));
        assertThat(answer.status()).as("POST /parts").isEqualTo(201);
        assertThat(answer.body().get("supplierId")).as("supplierId en la respuesta de POST /parts").isNotNull();
        return answer.body();
    }
}
