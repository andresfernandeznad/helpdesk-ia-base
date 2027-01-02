package dev.miacademia.helpdesk.database.grading;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;

/**
 * An empty database, separate from the one you play with. Use it in your own tests too:
 *
 * <pre>
 * var db = TestDatabase.migrated();
 * db.update("insert into agents (name, email) values ('Ana', 'ana@example.com')");
 * var rows = db.query("response-times", "2026-11-01T00:00:00Z", "2026-12-01T00:00:00Z");
 * </pre>
 */
public final class TestDatabase {

    private static final String SERVER = System.getenv().getOrDefault("HELPDESK_DB_SERVER", "localhost:5432");
    private static final String NAME = "helpdesk_test";
    private static final Path MIGRATIONS = Path.of("../backend/src/main/resources/db/migration");
    private static final Path QUERIES = Path.of("queries");
    private static final Pattern PARAMETER = Pattern.compile("\\$(\\d+)");

    /** Kept in a field because the JVM forgets the level of a logger that nobody references. */
    private static final Logger FLYWAY_LOG = Logger.getLogger("org.flywaydb");

    static {
        FLYWAY_LOG.setLevel(Level.WARNING);
    }

    private TestDatabase() {}

    /** A new database without tables. */
    public static TestDatabase empty() {
        try (var connection = connect("helpdesk"); var statement = connection.createStatement()) {
            statement.execute("drop database if exists " + NAME + " with (force)");
            statement.execute("create database " + NAME);
        } catch (SQLException e) {
            throw new AssertionError("No se puede usar PostgreSQL en " + SERVER
                    + ". Arráncalo con «docker compose up -d --wait». Detalle: " + e.getMessage(), e);
        }
        return new TestDatabase();
    }

    /** A new database with all your migrations. */
    public static TestDatabase migrated() {
        return empty().migrateTo("latest");
    }

    /** Applies your migrations up to that version, as the application will do when it starts. */
    public TestDatabase migrateTo(String version) {
        Flyway.configure()
                .dataSource(url(NAME), "helpdesk", "helpdesk")
                .locations("filesystem:" + MIGRATIONS)
                .target(version)
                .load()
                .migrate();
        return this;
    }

    public Connection connect() throws SQLException {
        return connect(NAME);
    }

    private static Connection connect(String database) throws SQLException {
        return DriverManager.getConnection(url(database), "helpdesk", "helpdesk");
    }

    private static String url(String database) {
        // "unspecified" lets PostgreSQL decide the type of each text parameter, as psql does
        return "jdbc:postgresql://" + SERVER + "/" + database + "?stringtype=unspecified";
    }

    /** Runs a statement with "?" parameters and returns its rows, if any. Each row is column → value. */
    public List<Map<String, Object>> update(String sql, Object... parameters) {
        try (var connection = connect()) {
            return execute(connection, sql, parameters);
        } catch (SQLException e) {
            throw new DatabaseError(e);
        }
    }

    /** Runs queries/NAME.sql, where the parameters are $1, $2... */
    public List<Map<String, Object>> query(String name, Object... parameters) {
        try (var connection = connect()) {
            return query(connection, name, parameters);
        } catch (SQLException e) {
            throw new DatabaseError(e);
        }
    }

    static List<Map<String, Object>> query(Connection connection, String name, Object... parameters) throws SQLException {
        return runFile(connection, "", name, parameters);
    }

    /** The JSON that EXPLAIN returns after running queries/NAME.sql. */
    String explain(String name, Object... parameters) {
        try (var connection = connect()) {
            return runFile(connection, "explain (analyze, buffers, format json) ", name, parameters)
                    .getFirst().values().iterator().next().toString();
        } catch (SQLException e) {
            throw new DatabaseError(e);
        }
    }

    private static List<Map<String, Object>> runFile(Connection connection, String prefix, String name,
            Object... parameters) throws SQLException {
        var file = QUERIES.resolve(name + ".sql");
        String sql;
        try {
            sql = Files.readString(file);
        } catch (IOException e) {
            throw new AssertionError("Falta el fichero database/queries/" + name + ".sql", e);
        }
        // Comments out first: a "$1" or a "?" inside them is not a parameter
        sql = sql.replaceAll("--[^\n]*", "").strip().replaceAll(";\\s*$", "");
        List<Object> used = new ArrayList<>();
        var jdbc = PARAMETER.matcher(sql).replaceAll(match -> {
            int position = Integer.parseInt(match.group(1));
            if (position < 1 || position > parameters.length) {
                throw new AssertionError(name + ".sql usa $" + position + ", pero recibe " + parameters.length + " parámetros");
            }
            used.add(parameters[position - 1]);
            return "?";
        });
        return execute(connection, prefix + jdbc, used.toArray());
    }

    private static List<Map<String, Object>> execute(Connection connection, String sql, Object... parameters)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                var value = parameters[i];
                // Numbers go as numbers; the rest (dates, keys...) as text, and PostgreSQL converts it
                if (value == null || value instanceof Number) statement.setObject(i + 1, value);
                else statement.setString(i + 1, value.toString());
            }
            List<Map<String, Object>> rows = new ArrayList<>();
            if (statement.execute()) {
                try (ResultSet result = statement.getResultSet()) {
                    var columns = result.getMetaData();
                    while (result.next()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int i = 1; i <= columns.getColumnCount(); i++) {
                            row.put(columns.getColumnLabel(i), result.getObject(i));
                        }
                        rows.add(row);
                    }
                }
            }
            return rows;
        }
    }

    /** What PostgreSQL has rejected. The state is its error code: 23502, 23514... */
    public static final class DatabaseError extends RuntimeException {
        private final String state;

        DatabaseError(SQLException cause) {
            super(cause.getMessage(), cause);
            this.state = cause.getSQLState();
        }

        public String state() {
            return state;
        }
    }
}
