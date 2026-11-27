package reservation.db;

import reservation.model.Salle;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** CRUD des salles (JDBC). */
public class SalleDAO {

    private Salle map(ResultSet rs) throws SQLException {
        return new Salle(rs.getInt("id"), rs.getString("nom"), rs.getString("type"),
                rs.getInt("capacite"), rs.getBoolean("disponible"));
    }

    public List<Salle> findAll() throws SQLException {
        List<Salle> liste = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, nom, type, capacite, disponible FROM Salle ORDER BY nom")) {
            while (rs.next()) liste.add(map(rs));
        }
        return liste;
    }

    public int insert(Salle s) throws SQLException {
        String sql = "INSERT INTO Salle (nom, type, capacite, disponible) VALUES (?,?,?,?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, s.getNom());
            ps.setString(2, s.getType());
            ps.setInt(3, s.getCapacite());
            ps.setBoolean(4, s.isDisponible());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean update(Salle s) throws SQLException {
        String sql = "UPDATE Salle SET nom=?, type=?, capacite=?, disponible=? WHERE id=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getNom());
            ps.setString(2, s.getType());
            ps.setInt(3, s.getCapacite());
            ps.setBoolean(4, s.isDisponible());
            ps.setInt(5, s.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM Salle WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }
}
