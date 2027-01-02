package dev.miacademia.helpdesk.security;

import dev.miacademia.helpdesk.HelpDeskApplication;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

/** Your application, started on a free port against the test database. Several can share it. */
final class Server implements AutoCloseable {

    private static final String HOST = System.getenv().getOrDefault("HELPDESK_DB_SERVER", "localhost:5432");
    private static final String NAME = "helpdesk_security_test";
    private static boolean databaseReady;

    private final ConfigurableApplicationContext context;

    private Server(ConfigurableApplicationContext context) {
        this.context = context;
    }

    static synchronized Server start(Class<?>... extraConfiguration) {
        if (!databaseReady) createDatabase();
        databaseReady = true;
        var context = new SpringApplicationBuilder(HelpDeskApplication.class)
                .sources(extraConfiguration)
                // Command line arguments win over application.properties and environment variables
                .run("--server.port=0", "--spring.datasource.url=" + url(NAME), "--spring.datasource.username=helpdesk",
                        "--spring.datasource.password=helpdesk", "--spring.main.banner-mode=off");
        return new Server(context);
    }

    int port() {
        return ((WebServerApplicationContext) context).getWebServer().getPort();
    }

    @Override
    public void close() {
        context.close();
    }

    private static void createDatabase() {
        try (var connection = DriverManager.getConnection(url("helpdesk"), "helpdesk", "helpdesk");
                var statement = connection.createStatement()) {
            statement.execute("drop database if exists " + NAME + " with (force)");
            statement.execute("create database " + NAME);
        } catch (SQLException e) {
            throw new AssertionError("No se puede usar PostgreSQL en " + HOST
                    + ". Arráncalo con «docker compose up -d --wait». Detalle: " + e.getMessage(), e);
        }
    }

    private static String url(String database) {
        return "jdbc:postgresql://" + HOST + "/" + database;
    }

    /** Looks at the database directly, without going through your application. */
    static List<Map<String, Object>> sql(String sql, Object... parameters) {
        try (Connection connection = DriverManager.getConnection(url(NAME), "helpdesk", "helpdesk");
                var statement = connection.prepareStatement(sql)) {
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
        } catch (SQLException e) {
            throw new AssertionError("La base de datos ha rechazado «" + sql + "»: " + e.getMessage(), e);
        }
    }

    /** Somebody of the team who can log in with {@link #PASSWORD}. */
    static void person(String email, String role) {
        sql("insert into agents (name, email, role, password_hash) select ?, ?, ?, ? where not exists (select 1 from agents where lower(email) = lower(?))",
                email.split("@")[0], email, role, "{bcrypt}$2a$10$R7xIdoA3.nReP9Td2GZyb.mZbWQSixKLIrQG4RbbxXqcCp5qbbD/K", email);
    }

    static final String PASSWORD = "una clave larga de prueba";
}
