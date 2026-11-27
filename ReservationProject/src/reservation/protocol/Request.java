package reservation.protocol;

import java.io.Serializable;

/** Requête envoyée par le client au serveur. */
public class Request implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Action action;
    private final Serializable payload;

    public Request(Action action, Serializable payload) {
        this.action = action;
        this.payload = payload;
    }

    public Request(Action action) { this(action, null); }

    public Action getAction() { return action; }
    public Serializable getPayload() { return payload; }

    @Override
    public String toString() { return "Request[" + action + "]"; }
}
