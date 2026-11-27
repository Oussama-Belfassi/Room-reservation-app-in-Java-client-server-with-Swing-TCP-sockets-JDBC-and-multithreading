package reservation.protocol;

/** Opérations supportées par le protocole client / serveur. */
public enum Action {
    LOGIN,
    LIST_SALLES,
    LIST_RESERVATIONS,
    SEARCH_RESERVATIONS,
    ADD_RESERVATION,
    UPDATE_RESERVATION,
    CANCEL_RESERVATION,
    DELETE_RESERVATION,
    STATS,
    ADD_SALLE,
    UPDATE_SALLE,
    DELETE_SALLE,
    LOG_EVENT,
    LOGOUT
}
