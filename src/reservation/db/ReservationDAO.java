package reservation.db;

import reservation.model.Reservation;
import reservation.model.Statistiques;
import reservation.service.BusinessException;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Opérations CRUD sur les réservations avec JDBC.
 * Anti-conflit : transaction + verrou de ligne (SELECT ... FOR UPDATE sur la salle) + trigger SQL de secours.
 */
public class ReservationDAO {
    public static final String MSG_INDISPONIBLE = "Salle indisponible : ce créneau chevauche une réservation existante.";

    private static final String SELECT_BASE =
            "SELECT r.id, r.idUtilisateur, r.idSalle, r.`date`, r.heureDebut, r.heureFin, r.motif, r.statut,"
          + " u.nom AS nomUtilisateur, s.nom AS nomSalle"
          + " FROM Reservation r JOIN Utilisateur u ON u.id = r.idUtilisateur JOIN Salle s ON s.id = r.idSalle";

    private Reservation map(ResultSet rs) throws SQLException {
        Reservation r = new Reservation();
        r.setId(rs.getInt("id"));
        r.setIdUtilisateur(rs.getInt("idUtilisateur"));
        r.setIdSalle(rs.getInt("idSalle"));
        r.setDate(rs.getDate("date").toLocalDate());
        r.setHeureDebut(rs.getTime("heureDebut").toLocalTime());
        r.setHeureFin(rs.getTime("heureFin").toLocalTime());
        r.setMotif(rs.getString("motif"));
        r.setStatut(rs.getString("statut"));
        r.setNomUtilisateur(rs.getString("nomUtilisateur"));
        r.setNomSalle(rs.getString("nomSalle"));
        return r;
    }

    // ------------------------------------------------------------------ lecture

    public List<Reservation> findAll() throws SQLException {
        return search(null);
    }

    /** Recherche par mot-clé (salle, utilisateur, motif, statut, date). Mot-clé vide = tout. */
    public List<Reservation> search(String motCle) throws SQLException {
        boolean filtre = motCle != null && !motCle.trim().isEmpty();
        String sql = SELECT_BASE + (filtre
                ? " WHERE s.nom LIKE ? OR u.nom LIKE ? OR r.motif LIKE ? OR r.statut LIKE ? OR CAST(r.`date` AS CHAR) LIKE ?"
                : "")
                + " ORDER BY r.`date` DESC, r.heureDebut";
        List<Reservation> liste = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (filtre) {
                String like = "%" + motCle.trim() + "%";
                for (int i = 1; i <= 5; i++) ps.setString(i, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) liste.add(map(rs));
            }
        }
        return liste;
    }

    public Reservation findById(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_BASE + " WHERE r.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    // ------------------------------------------------------------------ écriture

    /** Ajoute une réservation de façon atomique. @return l'id généré. */
    public int insert(Reservation r) throws SQLException, BusinessException {
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verrouillerSalle(c, r.getIdSalle());
                if (conflit(c, r.getIdSalle(), r.getDate(), r.getHeureDebut(), r.getHeureFin(), 0)) {
                    throw new BusinessException(MSG_INDISPONIBLE);
                }
                String sql = "INSERT INTO Reservation (idUtilisateur, idSalle, `date`, heureDebut, heureFin, motif, statut)"
                        + " VALUES (?,?,?,?,?,?,?)";
                int id;
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, r.getIdUtilisateur());
                    ps.setInt(2, r.getIdSalle());
                    ps.setDate(3, Date.valueOf(r.getDate()));
                    ps.setTime(4, Time.valueOf(r.getHeureDebut()));
                    ps.setTime(5, Time.valueOf(r.getHeureFin()));
                    ps.setString(6, r.getMotif());
                    ps.setString(7, Reservation.CONFIRMEE);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        id = rs.getInt(1);
                    }
                }
                c.commit();
                return id;
            } catch (BusinessException e) {
                c.rollback();
                throw e;
            } catch (SQLException e) {
                c.rollback();
                traduire(e);
                throw e;
            }
        }
    }

    /** Modifie salle / date / horaires / motif d'une réservation confirmée. */
    public void update(Reservation r) throws SQLException, BusinessException {
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verrouillerSalle(c, r.getIdSalle());
                if (conflit(c, r.getIdSalle(), r.getDate(), r.getHeureDebut(), r.getHeureFin(), r.getId())) {
                    throw new BusinessException(MSG_INDISPONIBLE);
                }
                String sql = "UPDATE Reservation SET idSalle=?, `date`=?, heureDebut=?, heureFin=?, motif=? WHERE id=?";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setInt(1, r.getIdSalle());
                    ps.setDate(2, Date.valueOf(r.getDate()));
                    ps.setTime(3, Time.valueOf(r.getHeureDebut()));
                    ps.setTime(4, Time.valueOf(r.getHeureFin()));
                    ps.setString(5, r.getMotif());
                    ps.setInt(6, r.getId());
                    ps.executeUpdate();
                }
                c.commit();
            } catch (BusinessException e) {
                c.rollback();
                throw e;
            } catch (SQLException e) {
                c.rollback();
                traduire(e);
                throw e;
            }
        }
    }

    /** Annulation = statut ANNULEE (la ligne est conservée pour l'historique). */
    public boolean cancel(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE Reservation SET statut = 'ANNULEE' WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** Suppression définitive. */
    public boolean delete(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM Reservation WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // ------------------------------------------------------------------ statistiques

    public Statistiques statistiques() throws SQLException {
        Statistiques st = new Statistiques();
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*), COALESCE(SUM(statut='CONFIRMEE'),0),"
                    + " COALESCE(SUM(statut='ANNULEE'),0), COALESCE(SUM(`date`=CURDATE() AND statut='CONFIRMEE'),0)"
                    + " FROM Reservation")) {
                rs.next();
                st.totalReservations = rs.getInt(1);
                st.confirmees = rs.getInt(2);
                st.annulees = rs.getInt(3);
                st.aujourdhui = rs.getInt(4);
            }
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*), COALESCE(SUM(disponible),0) FROM Salle")) {
                rs.next();
                st.totalSalles = rs.getInt(1);
                st.sallesDisponibles = rs.getInt(2);
            }
            try (ResultSet rs = s.executeQuery("SELECT s.nom, COUNT(r.id) FROM Salle s"
                    + " LEFT JOIN Reservation r ON r.idSalle = s.id AND r.statut = 'CONFIRMEE'"
                    + " GROUP BY s.id, s.nom ORDER BY s.nom")) {
                while (rs.next()) st.parSalle.put(rs.getString(1), rs.getInt(2));
            }
        }
        return st;
    }

    // ------------------------------------------------------------------ utilitaires

    /** Verrou de ligne sur la salle : sérialise les réservations concurrentes d'une même salle. */
    private void verrouillerSalle(Connection c, int idSalle) throws SQLException, BusinessException {
        try (PreparedStatement ps = c.prepareStatement("SELECT disponible FROM Salle WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, idSalle);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new BusinessException("Salle introuvable.");
                if (!rs.getBoolean(1)) throw new BusinessException("Cette salle est actuellement indisponible.");
            }
        }
    }

    private boolean conflit(Connection c, int idSalle, LocalDate date, LocalTime debut, LocalTime fin, int exclureId)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM Reservation WHERE idSalle = ? AND `date` = ? AND statut = 'CONFIRMEE'"
                + " AND heureDebut < ? AND heureFin > ? AND id <> ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idSalle);
            ps.setDate(2, Date.valueOf(date));
            ps.setTime(3, Time.valueOf(fin));
            ps.setTime(4, Time.valueOf(debut));
            ps.setInt(5, exclureId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** Le trigger SQL signale un chevauchement par SQLSTATE 45000. */
    private void traduire(SQLException e) throws BusinessException {
        if ("45000".equals(e.getSQLState())) {
            throw new BusinessException(MSG_INDISPONIBLE + " (refusé par la base de données)");
        }
    }
}
