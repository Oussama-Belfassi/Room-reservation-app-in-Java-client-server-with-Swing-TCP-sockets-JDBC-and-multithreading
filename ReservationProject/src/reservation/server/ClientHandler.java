package reservation.server;

import reservation.db.*;
import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Utilisateur;
import reservation.protocol.Request;
import reservation.protocol.Response;
import reservation.util.SerialFilter;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;

/** Traite un client connecté dans son propre thread. */
public class ClientHandler implements Runnable {

    /**
     * Verrou commun à tous les clients : les opérations de réservation (ajout, modification)
     * sont exécutées l'une après l'autre côté serveur. La base de données garantit en plus
     * l'exclusion (SELECT ... FOR UPDATE), même si plusieurs serveurs partageaient la base.
     */
    private static final Object RESERVATION_LOCK = new Object();

    private final Socket socket;
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();
    private final SalleDAO salleDAO = new SalleDAO();
    private final ReservationDAO reservationDAO = new ReservationDAO();
    private Utilisateur user; // null tant que non authentifié

    public ClientHandler(Socket socket) { this.socket = socket; }

    @Override
    public void run() {
        String remote = String.valueOf(socket.getRemoteSocketAddress());
        ActivityLogger.log(null, "CONNEXION", "Client connecté : " + remote);
        try (Socket s = socket;
             ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream())) {
            out.flush();
            ObjectInputStream in = new ObjectInputStream(s.getInputStream());
            in.setObjectInputFilter(SerialFilter.get());
            while (true) {
                Request req;
                try {
                    req = (Request) in.readObject();
                } catch (EOFException e) {
                    break; // le client a fermé la connexion
                }
                Response resp = handle(req);
                out.writeObject(resp);
                out.flush();
                out.reset(); // évite que le flux ne remette en cache d'anciens objets
                if (req.getAction() == reservation.protocol.Action.LOGOUT) break;
            }
        } catch (SocketException e) {
            // connexion coupée brutalement : rien de grave
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            ActivityLogger.log(userName(), "ERREUR_RESEAU", e.toString());
        } finally {
            ActivityLogger.log(userName(), "DECONNEXION", "Client déconnecté : " + remote);
        }
    }

    private String userName() { return user == null ? null : user.getEmail(); }

    // ------------------------------------------------------------ dispatch

    private Response handle(Request req) {
        String op = req.getAction().name();
        Response resp;
        try {
            resp = dispatch(req);
        } catch (BusinessException e) {
            resp = Response.error(e.getMessage());
        } catch (SQLException e) {
            resp = Response.error("Erreur de base de données : " + e.getMessage());
        } catch (ClassCastException | NullPointerException e) {
            resp = Response.error("Requête invalide.");
        }
        if (req.getAction() != reservation.protocol.Action.LOG_EVENT) {
            ActivityLogger.log(userName(), op, (resp.isSuccess() ? "SUCCES" : "ECHEC") + " - " + resp.getMessage());
        }
        return resp;
    }

    private Response dispatch(Request req) throws SQLException, BusinessException {
        if (req.getAction() == reservation.protocol.Action.LOGIN) return login(req);
        if (user == null) return Response.error("Authentification requise.");

        switch (req.getAction()) {
            case LOGOUT:
                return Response.ok("Déconnexion.");
            case LIST_SALLES:
                return Response.ok("Salles", new java.util.ArrayList<>(salleDAO.findAll()));
            case LIST_RESERVATIONS:
                return Response.ok("Réservations", new java.util.ArrayList<>(reservationDAO.findAll()));
            case SEARCH_RESERVATIONS: {
                String kw = (String) req.getPayload();
                return Response.ok("Recherche « " + kw + " »", new java.util.ArrayList<>(reservationDAO.search(kw)));
            }
            case STATS:
                return Response.ok("Statistiques", reservationDAO.stats());
            case ADD_RESERVATION: {
                Reservation r = (Reservation) req.getPayload();
                r.setIdUtilisateur(user.getId()); // on ne fait jamais confiance au client
                synchronized (RESERVATION_LOCK) {
                    r = reservationDAO.insert(r);
                }
                return Response.ok("Réservation n°" + r.getId() + " confirmée.", r);
            }
            case UPDATE_RESERVATION: {
                Reservation r = (Reservation) req.getPayload();
                checkOwner(r.getId());
                synchronized (RESERVATION_LOCK) {
                    reservationDAO.update(r);
                }
                return Response.ok("Réservation n°" + r.getId() + " modifiée.");
            }
            case CANCEL_RESERVATION: {
                int id = (Integer) req.getPayload();
                checkOwner(id);
                synchronized (RESERVATION_LOCK) {
                    reservationDAO.cancel(id);
                }
                return Response.ok("Réservation n°" + id + " annulée.");
            }
            case DELETE_RESERVATION: {
                int id = (Integer) req.getPayload();
                checkOwner(id);
                synchronized (RESERVATION_LOCK) {
                    reservationDAO.delete(id);
                }
                return Response.ok("Réservation n°" + id + " supprimée.");
            }
            case ADD_SALLE: {
                requireAdmin();
                Salle s = salleDAO.insert((Salle) req.getPayload());
                return Response.ok("Salle « " + s.getNom() + " » ajoutée.", s);
            }
            case UPDATE_SALLE: {
                requireAdmin();
                Salle s = (Salle) req.getPayload();
                salleDAO.update(s);
                return Response.ok("Salle « " + s.getNom() + " » modifiée.");
            }
            case DELETE_SALLE: {
                requireAdmin();
                salleDAO.delete((Integer) req.getPayload());
                return Response.ok("Salle supprimée.");
            }
            case LOG_EVENT:
                ActivityLogger.log(userName(), String.valueOf(req.getPayload()), "SUCCES - action côté client");
                return Response.ok("Journalisé.");
            default:
                return Response.error("Opération inconnue.");
        }
    }

    private Response login(Request req) throws SQLException {
        String[] cred = (String[]) req.getPayload();
        Utilisateur u = utilisateurDAO.authenticate(cred[0], cred[1]);
        if (u == null) return Response.error("Email ou mot de passe incorrect.");
        this.user = u;
        return Response.ok("Bienvenue " + u.getNom() + ".", u);
    }

    private void requireAdmin() throws BusinessException {
        if (!user.isAdmin()) throw new BusinessException("Accès refusé : réservé à l'administrateur.");
    }

    /** Un utilisateur ne peut modifier que ses propres réservations ; l'admin peut tout modifier. */
    private void checkOwner(int reservationId) throws SQLException, BusinessException {
        Reservation existing = reservationDAO.findById(reservationId);
        if (existing == null) throw new BusinessException("Réservation introuvable.");
        if (!user.isAdmin() && existing.getIdUtilisateur() != user.getId()) {
            throw new BusinessException("Accès refusé : cette réservation appartient à un autre utilisateur.");
        }
    }
}
