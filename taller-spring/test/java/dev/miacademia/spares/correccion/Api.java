package dev.miacademia.spares.correccion;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Your application, started for real on a free port, with a pretend warehouse and its own database. */
final class Api implements AutoCloseable {

    private static final String SERVER = System.getenv().getOrDefault("SPARES_DB_SERVER", "localhost:5434");
    private static final String NAME = "spares_test";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** What the warehouse has been asked to prepare, as it arrived. */
    final List<String> boxes = new CopyOnWriteArrayList<>();

    volatile long warehouseDelay;
    volatile int warehouseStatus = 202;

    private final HttpServer warehouse;
    private ConfigurableApplicationContext context;

    private Api() {
        try {
            warehouse = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        warehouse.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        warehouse.createContext("/boxes", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                Thread.sleep(warehouseDelay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            boxes.add(body);
            exchange.sendResponseHeaders(warehouseStatus, -1);
            exchange.close();
        });
        warehouse.start();
    }

    /** On an empty database, where your migrations are applied when it starts. */
    static Api start(String... extra) {
        emptyDatabase();
        return another(extra);
    }

    /** One more copy of the application, on the database that is already there. */
    static Api another(String... extra) {
        var api = new Api();
        var url = "http://localhost:" + api.warehouse.getAddress().getPort();
        List<String> arguments = new ArrayList<>(List.of("--server.port=0", "--spring.main.banner-mode=off",
                "--spring.datasource.url=" + database(NAME), "--spring.datasource.username=spares", "--spring.datasource.password=spares",
                // The name of the property is yours to decide
                "--warehouse.url=" + url, "--warehouse.base-url=" + url,
                // Limiting the page in memory reads every order: here it is an error
                "--spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true"));
        arguments.addAll(List.of(extra));
        try {
            api.context = new SpringApplication(application(), StatementCounter.class).run(arguments.toArray(String[]::new));
        } catch (RuntimeException e) {
            api.warehouse.stop(0);
            Throwable root = e;
            while (root.getCause() != null) root = root.getCause();
            throw new AssertionError("La aplicación no arranca: " + root.getMessage(), e);
        }
        return api;
    }

    private static Class<?> application() {
        try {
            return Class.forName("dev.miacademia.spares.SparesApplication");
        } catch (ClassNotFoundException e) {
            throw new AssertionError("Falta la clase dev.miacademia.spares.SparesApplication", e);
        }
    }

    ConfigurableApplicationContext context() {
        return context;
    }

    record Answer(int status, JsonNode body) {}

    Answer get(String path) {
        return send("GET", path, null, null);
    }

    Answer post(String path, Object body) {
        return send("POST", path, "application/json", body == null ? "" : JSON.writeValueAsString(body));
    }

    Answer postText(String path, String body) {
        return send("POST", path, "text/plain; charset=UTF-8", body);
    }

    Answer delete(String path) {
        return send("DELETE", path, null, null);
    }

    private Answer send(String method, String path, String type, String body) {
        var port = ((WebServerApplicationContext) context).getWebServer().getPort();
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(60))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (type != null) request.header("Content-Type", type);
        try {
            var response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Answer(response.statusCode(), response.body().isBlank() ? JSON.nullNode() : JSON.readTree(response.body()));
        } catch (java.io.IOException | InterruptedException e) {
            throw new AssertionError("La API no ha contestado a " + method + " " + path + ": " + e, e);
        }
    }

    @Override
    public void close() {
        context.close();
        warehouse.stop(0);
    }

    // ---- The database, without going through the application

    static void emptyDatabase() {
        try (var connection = DriverManager.getConnection(database("postgres"), "spares", "spares"); var statement = connection.createStatement()) {
            statement.execute("drop database if exists " + NAME + " with (force)");
            statement.execute("create database " + NAME);
        } catch (SQLException e) {
            throw new AssertionError("No se puede usar PostgreSQL en " + SERVER + ": " + e.getMessage(), e);
        }
    }

    static String database(String name) {
        return "jdbc:postgresql://" + SERVER + "/" + name;
    }

    static String testDatabase() {
        return database(NAME);
    }

    static List<Map<String, Object>> sql(String sql, Object... parameters) {
        try {
            return sqlOrFail(sql, parameters);
        } catch (SQLException e) {
            throw new AssertionError("La base de datos ha rechazado «" + sql + "»: " + e.getMessage(), e);
        }
    }

    static List<Map<String, Object>> sqlOrFail(String sql, Object... parameters) throws SQLException {
        try (var connection = DriverManager.getConnection(testDatabase(), "spares", "spares"); var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) statement.setObject(i + 1, parameters[i]);
            List<Map<String, Object>> rows = new ArrayList<>();
            if (statement.execute()) {
                var result = statement.getResultSet();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= result.getMetaData().getColumnCount(); i++) {
                        row.put(result.getMetaData().getColumnLabel(i), result.getObject(i));
                    }
                    rows.add(row);
                }
            }
            return rows;
        }
    }

    static Object value(String sql, Object... parameters) {
        return sql(sql, parameters).getFirst().values().iterator().next();
    }

    static long part(String code, int stock) {
        return (Long) value("insert into parts (code, name, supplier_name, price, stock) values (?, ?, 'Kestrel', 10, ?) returning id",
                code, "Pieza " + code, stock);
    }

    /** A pending order created that many days ago, with one line of each part. */
    static long order(String customer, int daysAgo, long... parts) {
        long id = (Long) value("insert into orders (customer, status, created_at, total) values (?, 'PENDING', now() - ? * interval '1 day', ?) returning id",
                customer, daysAgo, 10 * parts.length);
        for (long part : parts) sql("insert into order_lines (order_id, part_id, quantity, price) values (?, ?, 1, 10)", id, part);
        return id;
    }

    /** What the migrations you received said, to apply them by hand. */
    static String original(String file) {
        try {
            return Files.readString(Path.of("target/original", file));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }
}
