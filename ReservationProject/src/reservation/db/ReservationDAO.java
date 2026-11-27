package reservation.db;

import reservation.model.Reservation;
import reservation.model.Stats;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Opérations CRUD sur les réservations (JDBC).
 *
 * Anti-conflit garanti PAR LA BASE : chaque création / modification se fait dans une
 * transaction qui verrouille la ligne de la salle (SELECT ... FOR UPDATE). Deux
 * transactions concurrentes sur la même salle sont donc sérialisées par InnoDB ;
 * la seconde voit la réservation de la première et reçoit « salle indisponible ».
 */
public class ReservationDAO {

    private static final String SELECT =
            "SELECT r.id, r.idUtilisateur, r.idSalle, r.date, r.heureDebut, r.heureFin, r.motif, r.statut, "
          + "u.nom AS nomUtilisateur, s.nom AS nomSalle "
          + "FROM Reservation r JOIN Utilisateur u ON u.id = r.idUtilisateur "
          + "JOIN Salle s ON s.id = r.idSalle ";
    private static final String ORDER = " ORDER BY r.date DESC, r.heureDebut, r.id";

    // ------------------------------------------------------------ lecture

    public List<Reservation> findAll() throws SQLException {
        return query(SELECT + ORDER);
    }

    public List<Reservation> search(String keyword) throws SQLException {
        String like = "%" + keyword.trim() + "%";
        String sql = SELECT + "WHERE r.motif LIKE ? OR s.nom LIKE ? OR u.nom LIKE ? "
                + "OR CAST(r.date AS CHAR) LIKE ? OR r.statut LIKE ?" + ORDER;
        return query(sql, like, like, like, like, like);
    }

    public Reservation findById(int id) throws SQLException {
        List<Reservation> l = query(SELECT + "WHERE r.id = ?", id);
        return l.isEmpty() ? null : l.get(0);
    }

    private List<Reservation> query(String sql, Object... params) throws SQLException {
        List<Reservation> list = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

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

    // ------------------------------------------------------------ écriture

    public Reservation insert(Reservation r) throws SQLException, BusinessException {
        validate(r, true);
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                checkRoomAndConflict(c, r, 0);
                String sql = "INSERT INTO Reservation (idUtilisateur, idSalle, date, heureDebut, heureFin, motif, statut) "
                           + "VALUES (?,?,?,?,?,?, 'CONFIRMEE')";
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, r.getIdUtilisateur());
                    ps.setInt(2, r.getIdSalle());
                    ps.setDate(3, Date.valueOf(r.getDate()));
                    ps.setTime(4, Time.valueOf(r.getHeureDebut()));
                    ps.setTime(5, Time.valueOf(r.getHeureFin()));
                    ps.setString(6, r.getMotif());
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) {
                        if (k.next()) r.setId(k.getInt(1));
                    }
                }
                c.commit();
                r.setStatut(Reservation.CONFIRMEE);
                return r;
            } catch (SQLException | BusinessException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public void update(Reservation r) throws SQLException, BusinessException {
        validate(r, false);
        try (Connection c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                checkRoomAndConflict(c, r, r.getId());
                String sql = "UPDATE Reservation SET idSalle=?, date=?, heureDebut=?, heureFin=?, motif=? "
                           + "WHERE id=? AND statut='CONFIRMEE'";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setInt(1, r.getIdSalle());
                    ps.setDate(2, Date.valueOf(r.getDate()));
                    ps.setTime(3, Time.valueOf(r.getHeureDebut()));
                    ps.setTime(4, Time.valueOf(r.getHeureFin()));
                    ps.setString(5, r.getMotif());
                    ps.setInt(6, r.getId());
                    if (ps.executeUpdate() == 0) {
                        throw new BusinessException("Réservation introuvable ou déjà annulée.");
                    }
                }
                c.commit();
            } catch (SQLException | BusinessException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public void cancel(int id) throws SQLException, BusinessException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE Reservation SET statut='ANNULEE' WHERE id=? AND statut='CONFIRMEE'")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new BusinessException("Réservation introuvable ou déjà annulée.");
        }
    }

    public void delete(int id) throws SQLException, BusinessException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM Reservation WHERE id=?")) {
            ps.setInt(1, id);
            if (ps.executeUpdate() == 0) throw new BusinessException("Réservation introuvable.");
        }
    }

    // ------------------------------------------------------------ règles

    private void validate(Reservation r, boolean isNew) throws BusinessException {
        if (r.getDate() == null || r.getHeureDebut() == null || r.getHeureFin() == null)
            throw new BusinessException("Date et horaires obligatoires.");
        if (!r.getHeureDebut().isBefore(r.getHeureFin()))
            throw new BusinessException("L'heure de début doit être antérieure à l'heure de fin.");
        if (r.getDate().isBefore(LocalDate.now()))
            throw new BusinessException("Impossible de réserver à une date passée.");
        if (r.getMotif() == null || r.getMotif().isBlank())
            throw new BusinessException("Le motif est obligatoire.");
    }

    /**
     * Verrouille la salle puis vérifie qu'elle est disponible et sans chevauchement.
     * Doit être appelée à l'intérieur d'une transaction.
     */
    private void checkRoomAndConflict(Connection c, Reservation r, int excludeId)
            throws SQLException, BusinessException {
        try (PreparedStatement ps = c.prepareStatement("SELECT disponible FROM Salle WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, r.getIdSalle());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new BusinessException("Salle introuvable.");
                if (!rs.getBoolean(1)) throw new BusinessException("Salle indisponible : elle n'est pas ouverte à la réservation.");
            }
        }
        String sql = "SELECT heureDebut, heureFin FROM Reservation "
                   + "WHERE idSalle = ? AND date = ? AND statut = 'CONFIRMEE' AND id <> ? "
                   + "AND heureDebut < ? AND heureFin > ? LIMIT 1";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, r.getIdSalle());
            ps.setDate(2, Date.valueOf(r.getDate()));
            ps.setInt(3, excludeId);
            ps.setTime(4, Time.valueOf(r.getHeureFin()));
            ps.setTime(5, Time.valueOf(r.getHeureDebut()));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw new BusinessException("Salle indisponible : elle est déjà réservée le " + r.getDate()
                            + " de " + hhmm(rs.getTime(1)) + " à " + hhmm(rs.getTime(2)) + ".");
                }
            }
        }
    }

    private static String hhmm(Time t) { return t.toString().substring(0, 5); }

    // ------------------------------------------------------------ statistiques

    public Stats stats() throws SQLException {
        Stats st = new Stats();
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery(
                    "SELECT COUNT(*), COALESCE(SUM(statut='CONFIRMEE'),0), COALESCE(SUM(statut='ANNULEE'),0), "
                  + "COALESCE(SUM(date = CURDATE() AND statut='CONFIRMEE'),0) FROM Reservation")) {
                rs.next();
                st.totalReservations = rs.getInt(1);
                st.confirmees = rs.getInt(2);
                st.annulees = rs.getInt(3);
                st.aujourdhui = rs.getInt(4);
            }
            try (ResultSet rs = s.executeQuery(
                    "SELECT COUNT(*), COALESCE(SUM(disponible),0) FROM Salle")) {
                rs.next();
                st.totalSalles = rs.getInt(1);
                st.sallesDisponibles = rs.getInt(2);
            }
            try (ResultSet rs = s.executeQuery(
                    "SELECT s.nom, COUNT(r.id) FROM Salle s LEFT JOIN Reservation r "
                  + "ON r.idSalle = s.id AND r.statut='CONFIRMEE' GROUP BY s.id, s.nom ORDER BY s.nom")) {
                while (rs.next()) st.parSalle.put(rs.getString(1), rs.getInt(2));
            }
        }
        return st;
    }
}
