package reservation.db;

/** Erreur métier (message destiné à l'utilisateur : salle indisponible, droits insuffisants...). */
public class BusinessException extends Exception {
    private static final long serialVersionUID = 1L;

    public BusinessException(String message) { super(message); }
}
