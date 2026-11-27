package reservation.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Accès à la base ReservationDB via JDBC.
 * Paramètres lus dans config/db.properties (ou -Ddb.url=... -Ddb.user=... -Ddb.password=...).
 */
public final class DatabaseConnection {
    private static final String DEFAULT_URL = "jdbc:mariadb://localhost:3306/ReservationDB";
    private static final Properties PROPS = loadProperties();

    private DatabaseConnection() { }

    private static Properties loadProperties() {
        Properties p = new Properties();
        p.setProperty("db.url", DEFAULT_URL);
        p.setProperty("db.user", "root");
        p.setProperty("db.password", "");
        for (String f : new String[]{"config/db.properties", "db.properties"}) {
            Path path = Path.of(f);
            if (Files.isRegularFile(path)) {
                try (InputStream in = Files.newInputStream(path)) {
                    p.load(in);
                    break;
                } catch (IOException e) {
                    System.err.println("Lecture de " + f + " impossible : " + e.getMessage());
                }
            }
        }
        for (String k : new String[]{"db.url", "db.user", "db.password"}) {
            String sys = System.getProperty(k);
            if (sys != null) p.setProperty(k, sys);
        }
        return p;
    }

    /** Ouvre une nouvelle connexion (à fermer par l'appelant, idéalement avec try-with-resources). */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(PROPS.getProperty("db.url"),
                PROPS.getProperty("db.user"), PROPS.getProperty("db.password"));
    }

    /** Exécute un script SQL (création de ReservationDB + données). Connexion SANS base sélectionnée. */
    public static void runScript(Path script) throws IOException, SQLException {
        String url = PROPS.getProperty("db.url").replaceFirst("^(jdbc:[a-z]+://[^/]+)/[^?]*", "$1/");
        StringBuilder sql = new StringBuilder();
        for (String line : Files.readAllLines(script, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.startsWith("--") || t.isEmpty()) continue;
            sql.append(line).append('\n');
        }
        try (Connection c = DriverManager.getConnection(url, PROPS.getProperty("db.user"),
                PROPS.getProperty("db.password")); Statement st = c.createStatement()) {
            for (String stmt : sql.toString().split(";\\s*\\n")) {
                if (!stmt.isBlank()) st.execute(stmt);
            }
        }
    }

    public static String getUrl() { return PROPS.getProperty("db.url"); }
}
