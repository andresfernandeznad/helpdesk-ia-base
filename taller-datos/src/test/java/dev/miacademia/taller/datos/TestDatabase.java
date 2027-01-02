package dev.miacademia.taller.datos;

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
 * A copy of the inherited database, separate from the one you play with. Use it in your own tests:
 *
 * <pre>
 * var db = TestDatabase.inherited().migrateTo("latest");
 * db.update("insert into cli (nom) values ('Ana')");
 * var rows = db.query("informe-anual", 2026);
 * </pre>
 */
public final class TestDatabase {

    private static final String SERVER = System.getenv().getOrDefault("TALLER_DB_SERVER", "localhost:5433");
    private static final String NAME = "alquiler_test";
    private static final String TEMPLATE = "alquiler_heredada";
    private static final Path MIGRATIONS = Path.of("migraciones");
    private static final Path QUERIES = Path.of("consultas");
    private static final Pattern PARAMETER = Pattern.compile("\\$(\\d+)");

    /** Kept in a field because the JVM forgets the level of a logger that nobody references. */
    private static final Logger FLYWAY_LOG = Logger.getLogger("org.flywaydb");

    private static boolean templateReady;

    static {
        FLYWAY_LOG.setLevel(Level.SEVERE);
    }

    private TestDatabase() {}

    /** The database as you received it: migrations 1 to 4 and six years of data. */
    public static TestDatabase inherited() {
        try (var connection = connect("postgres", "taller", "taller"); var statement = connection.createStatement()) {
            if (!templateReady) {
                statement.execute("drop database if exists " + TEMPLATE + " with (force)");
                statement.execute("create database " + TEMPLATE);
                fill();
                templateReady = true;
            }
            statement.execute("drop database if exists " + NAME + " with (force)");
            statement.execute("create database " + NAME + " template " + TEMPLATE);
        } catch (SQLException e) {
            throw new AssertionError("No se puede usar PostgreSQL en " + SERVER
                    + ". Arráncalo con «docker compose up -d --wait» desde taller-datos. Detalle: " + e.getMessage(), e);
        }
        return new TestDatabase();
    }

    private static void fill() throws SQLException {
        var original = Path.of("target/original");
        boolean grading = Files.exists(original);
        flyway(TEMPLATE, grading ? original.resolve("migraciones") : MIGRATIONS, "4").migrate();
        var seed = grading ? original.resolve("semilla.sql") : Path.of("datos/semilla.sql");
        try (var connection = connect(TEMPLATE, "taller", "taller"); var statement = connection.createStatement()) {
            statement.execute(read(seed));
        }
    }

    /** Applies your migrations up to that version ("latest" for all of them). */
    public TestDatabase migrateTo(String version) {
        flyway(NAME, MIGRATIONS, version).migrate();
        return this;
    }

    private static Flyway flyway(String database, Path migrations, String target) {
        return Flyway.configure()
                .dataSource(url(database), "taller", "taller")
                .locations("filesystem:" + migrations)
                // Without this, a "create index concurrently" would wait forever for Flyway's own transaction
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                // "9?" means "up to 9, even if there is no migration with that number"
                .target(target.equals("latest") ? target : target + "?")
                .load();
    }

    public Connection connect() throws SQLException {
        return connect(NAME, "taller", "taller");
    }

    public Connection connectAs(String user, String password) throws SQLException {
        return connect(NAME, user, password);
    }

    private static Connection connect(String database, String user, String password) throws SQLException {
        return DriverManager.getConnection(url(database), user, password);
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

    /** Runs consultas/NAME.sql, where the parameters are $1, $2... */
    public List<Map<String, Object>> query(String name, Object... parameters) {
        // Comments out first: a "$1" or a "?" inside them is not a parameter
        var sql = read(QUERIES.resolve(name + ".sql")).replaceAll("--[^\n]*", "").strip().replaceAll(";\\s*$", "")
                // The "?" operator of jsonb is written "??" in JDBC
                .replace("?", "??");
        List<Object> used = new ArrayList<>();
        var jdbc = PARAMETER.matcher(sql).replaceAll(match -> {
            int position = Integer.parseInt(match.group(1));
            if (position < 1 || position > parameters.length) {
                throw new AssertionError(name + ".sql usa $" + position + ", pero recibe " + parameters.length + " parámetros");
            }
            used.add(parameters[position - 1]);
            return "?";
        });
        return update(jdbc, used.toArray());
    }

    /** Runs a whole file with several statements in one transaction, like "psql -1 -f". */
    public void run(Path file) {
        var sql = read(file);
        try (var connection = connect(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute(sql);
            connection.commit();
        } catch (SQLException e) {
            throw new DatabaseError(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new AssertionError("Falta el fichero taller-datos/" + file, e);
        }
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
