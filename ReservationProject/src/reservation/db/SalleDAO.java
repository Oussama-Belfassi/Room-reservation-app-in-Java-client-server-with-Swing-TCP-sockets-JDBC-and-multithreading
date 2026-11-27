package reservation.db;

import reservation.model.Salle;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SalleDAO {

    public List<Salle> findAll() throws SQLException {
        List<Salle> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, nom, type, capacite, disponible FROM Salle ORDER BY nom")) {
            while (rs.next()) {
                list.add(new Salle(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getBoolean(5)));
            }
        }
        return list;
    }

    public Salle insert(Salle s) throws SQLException, BusinessException {
        validate(s);
        String sql = "INSERT INTO Salle (nom, type, capacite, disponible) VALUES (?,?,?,?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, s.getNom().trim());
            ps.setString(2, s.getType().trim());
            ps.setInt(3, s.getCapacite());
            ps.setBoolean(4, s.isDisponible());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                if (k.next()) s.setId(k.getInt(1));
            }
            return s;
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new BusinessException("Une salle portant le nom « " + s.getNom() + " » existe déjà.");
        }
    }

    public void update(Salle s) throws SQLException, BusinessException {
        validate(s);
        String sql = "UPDATE Salle SET nom=?, type=?, capacite=?, disponible=? WHERE id=?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getNom().trim());
            ps.setString(2, s.getType().trim());
            ps.setInt(3, s.getCapacite());
            ps.setBoolean(4, s.isDisponible());
            ps.setInt(5, s.getId());
            if (ps.executeUpdate() == 0) throw new BusinessException("Salle introuvable.");
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new BusinessException("Une salle portant le nom « " + s.getNom() + " » existe déjà.");
        }
    }

    public void delete(int id) throws SQLException, BusinessException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM Salle WHERE id=?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new BusinessException("Salle introuvable.");
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new BusinessException("Suppression impossible : la salle possède des réservations.");
        }
    }

    private void validate(Salle s) throws BusinessException {
        if (s.getNom() == null || s.getNom().isBlank()) throw new BusinessException("Le nom de la salle est obligatoire.");
        if (s.getType() == null || s.getType().isBlank()) throw new BusinessException("Le type de la salle est obligatoire.");
        if (s.getCapacite() <= 0) throw new BusinessException("La capacité doit être positive.");
    }
}
