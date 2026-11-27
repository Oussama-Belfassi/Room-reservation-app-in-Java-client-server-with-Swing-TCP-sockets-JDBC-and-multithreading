package reservation.client;

/** Le serveur a répondu par une erreur (identifiants faux, salle indisponible, accès refusé...). */
public class ServerException extends Exception {
    private static final long serialVersionUID = 1L;

    public ServerException(String message) { super(message); }
}
