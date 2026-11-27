package reservation.db;

import reservation.model.Utilisateur;
import reservation.util.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UtilisateurDAO {

    /** Retourne l'utilisateur si email + mot de passe sont corrects, sinon null. */
    public Utilisateur authenticate(String email, String password) throws SQLException {
        String sql = "SELECT id, nom, email, role FROM Utilisateur WHERE email = ? AND motDePasse = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, PasswordUtil.sha256(password));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Utilisateur(rs.getInt("id"), rs.getString("nom"),
                            rs.getString("email"), rs.getString("role"));
                }
            }
        }
        return null;
    }
}
