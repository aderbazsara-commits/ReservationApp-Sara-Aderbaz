package reservation.db;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Connexion JDBC à ReservationDB.
 * Paramètres lus dans config.properties (à côté du .jar), sinon valeurs par défaut (XAMPP / MySQL / MariaDB local).
 */
public final class DatabaseConnection {
    public static final String DB_NAME = "ReservationDB";
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = new FileInputStream("config.properties")) {
            PROPS.load(in);
        } catch (IOException e) {
            // pas de fichier : valeurs par défaut
        }
        try {
            Class.forName("org.mariadb.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            // un autre driver (ex. MySQL Connector/J) peut être présent dans le classpath
        }
    }

    private DatabaseConnection() { }

    private static String get(String cle, String defaut) {
        return PROPS.getProperty(cle, defaut).trim();
    }

    private static String baseUrl() {
        return "jdbc:" + get("db.scheme", "mariadb") + "://" + get("db.host", "localhost") + ":" + get("db.port", "3306") + "/";
    }

    /** Connexion à la base ReservationDB. */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(baseUrl() + DB_NAME + "?useUnicode=true&characterEncoding=UTF-8",
                get("db.user", "root"), get("db.password", ""));
    }

    /** Connexion au serveur SQL (sans base) : sert à créer ReservationDB si elle n'existe pas. */
    public static Connection getServerConnection() throws SQLException {
        return DriverManager.getConnection(baseUrl() + "?useUnicode=true&characterEncoding=UTF-8",
                get("db.user", "root"), get("db.password", ""));
    }
}
