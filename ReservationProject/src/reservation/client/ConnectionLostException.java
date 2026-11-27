package reservation.client;

import java.io.IOException;

/** La connexion avec le serveur est perdue (serveur arrêté, réseau coupé, délai dépassé). */
public class ConnectionLostException extends IOException {
    private static final long serialVersionUID = 1L;

    public ConnectionLostException(String message, Throwable cause) { super(message, cause); }
}
