package reservation.db;

import reservation.util.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Crée automatiquement ReservationDB (tables, clés primaires/étrangères, triggers anti-chevauchement)
 * et insère des utilisateurs / salles de démonstration au premier lancement du serveur.
 */
public final class DatabaseInitializer {
    private DatabaseInitializer() { }

    public static void init() throws SQLException {
        try (Connection c = DatabaseConnection.getServerConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS " + DatabaseConnection.DB_NAME
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement()) {
            // 1) Tables avec clés primaires et étrangères
            st.executeUpdate("CREATE TABLE IF NOT EXISTS Utilisateur ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " nom VARCHAR(100) NOT NULL,"
                    + " email VARCHAR(150) NOT NULL UNIQUE,"
                    + " motDePasse VARCHAR(64) NOT NULL,"
                    + " role ENUM('ADMIN','USER') NOT NULL DEFAULT 'USER'"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS Salle ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " nom VARCHAR(100) NOT NULL UNIQUE,"
                    + " type VARCHAR(50) NOT NULL,"
                    + " capacite INT NOT NULL,"
                    + " disponible BOOLEAN NOT NULL DEFAULT TRUE,"
                    + " CONSTRAINT chk_capacite CHECK (capacite > 0)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS Reservation ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " idUtilisateur INT NOT NULL,"
                    + " idSalle INT NOT NULL,"
                    + " `date` DATE NOT NULL,"
                    + " heureDebut TIME NOT NULL,"
                    + " heureFin TIME NOT NULL,"
                    + " motif VARCHAR(255),"
                    + " statut ENUM('CONFIRMEE','ANNULEE') NOT NULL DEFAULT 'CONFIRMEE',"
                    + " CONSTRAINT fk_res_utilisateur FOREIGN KEY (idUtilisateur) REFERENCES Utilisateur(id) ON DELETE CASCADE,"
                    + " CONSTRAINT fk_res_salle FOREIGN KEY (idSalle) REFERENCES Salle(id) ON DELETE CASCADE,"
                    + " CONSTRAINT chk_heures CHECK (heureFin > heureDebut),"
                    + " INDEX idx_res_salle_date (idSalle, `date`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            // 2) Garantie au niveau de la base : aucun chevauchement de réservations confirmées pour une même salle
            String check = " IF NEW.statut = 'CONFIRMEE' AND EXISTS ("
                    + "   SELECT 1 FROM Reservation r WHERE r.idSalle = NEW.idSalle AND r.`date` = NEW.`date`"
                    + "   AND r.statut = 'CONFIRMEE' AND r.heureDebut < NEW.heureFin AND r.heureFin > NEW.heureDebut"
                    + "   %s) THEN"
                    + "   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Salle indisponible pour ce creneau';"
                    + " END IF;";
            st.executeUpdate("DROP TRIGGER IF EXISTS trg_reservation_insert");
            st.executeUpdate("CREATE TRIGGER trg_reservation_insert BEFORE INSERT ON Reservation FOR EACH ROW BEGIN"
                    + String.format(check, "") + " END");
            st.executeUpdate("DROP TRIGGER IF EXISTS trg_reservation_update");
            st.executeUpdate("CREATE TRIGGER trg_reservation_update BEFORE UPDATE ON Reservation FOR EACH ROW BEGIN"
                    + String.format(check, "AND r.id <> NEW.id") + " END");

            // 3) Données de démonstration (uniquement si la base est vide)
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM Utilisateur")) {
                rs.next();
                if (rs.getInt(1) == 0) insererDonneesDemo(c);
            }
        }
    }

    private static void insererDonneesDemo(Connection c) throws SQLException {
        String sqlU = "INSERT INTO Utilisateur (nom, email, motDePasse, role) VALUES (?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sqlU)) {
            Object[][] users = {
                    {"Administrateur", "admin@reservation.ma", "admin123", "ADMIN"},
                    {"Ahmed Bennani", "ahmed@reservation.ma", "user123", "USER"},
                    {"Salma El Idrissi", "salma@reservation.ma", "user123", "USER"},
                    {"Youssef Alaoui", "youssef@reservation.ma", "user123", "USER"}};
            for (Object[] u : users) {
                ps.setString(1, (String) u[0]);
                ps.setString(2, (String) u[1]);
                ps.setString(3, PasswordUtil.sha256((String) u[2]));
                ps.setString(4, (String) u[3]);
                ps.executeUpdate();
            }
        }
        String sqlS = "INSERT INTO Salle (nom, type, capacite, disponible) VALUES (?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sqlS)) {
            Object[][] salles = {
                    {"Salle A101", "Cours", 40, true},
                    {"Salle B204", "Cours", 35, true},
                    {"Amphi 1", "Amphithéâtre", 200, true},
                    {"Labo Info 1", "Laboratoire", 30, true},
                    {"Salle de réunion R1", "Réunion", 12, true},
                    {"Labo Réseaux", "Laboratoire", 25, false}};
            for (Object[] s : salles) {
                ps.setString(1, (String) s[0]);
                ps.setString(2, (String) s[1]);
                ps.setInt(3, (Integer) s[2]);
                ps.setBoolean(4, (Boolean) s[3]);
                ps.executeUpdate();
            }
        }
        try (Statement st = c.createStatement()) {
            st.executeUpdate("INSERT INTO Reservation (idUtilisateur, idSalle, `date`, heureDebut, heureFin, motif, statut) VALUES"
                    + " (2, 1, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '08:30:00', '10:30:00', 'Cours de Java', 'CONFIRMEE'),"
                    + " (3, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '14:00:00', '16:00:00', 'Conférence', 'CONFIRMEE'),"
                    + " (4, 4, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '10:00:00', '12:00:00', 'TP Réseaux', 'CONFIRMEE'),"
                    + " (2, 5, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '15:00:00', '16:00:00', 'Réunion équipe', 'ANNULEE')");
        }
    }
}
