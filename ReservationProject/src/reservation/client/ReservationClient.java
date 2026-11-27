package reservation.client;

import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Stats;
import reservation.model.Utilisateur;
import reservation.protocol.Action;
import reservation.protocol.Request;
import reservation.protocol.Response;

import java.io.Closeable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;

/**
 * Client TCP : communique avec le serveur par Socket + ObjectOutputStream / ObjectInputStream.
 * Les méthodes sont bloquantes : l'interface Swing les appelle toujours dans un SwingWorker.
 */
public class ReservationClient implements Closeable {
    private static final int CONNECT_TIMEOUT_MS = 3000;
    private static final int READ_TIMEOUT_MS = 15000;

    private final String host;
    private final int port;
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private Utilisateur user;
    private String email;
    private String password; // gardé en mémoire pour se reconnecter automatiquement

    public ReservationClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    // ------------------------------------------------------------ connexion

    public synchronized void connect() throws ConnectionLostException {
        close();
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(READ_TIMEOUT_MS);
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
        } catch (IOException e) {
            close();
            throw new ConnectionLostException("Impossible de joindre le serveur " + host + ":" + port, e);
        }
    }

    public synchronized boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    /** Rétablit la connexion puis se ré-authentifie avec les derniers identifiants. */
    public synchronized void reconnect() throws ConnectionLostException, ServerException {
        connect();
        if (email != null) login(email, password);
    }

    @Override
    public synchronized void close() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        socket = null;
        out = null;
        in = null;
    }

    // ------------------------------------------------------------ envoi brut

    /** Envoie une requête et attend la réponse. Lève ConnectionLostException si le serveur ne répond plus. */
    public synchronized Response send(Request request) throws ConnectionLostException {
        if (!isConnected()) throw new ConnectionLostException("Non connecté au serveur.", null);
        try {
            out.writeObject(request);
            out.flush();
            out.reset();
            return (Response) in.readObject();
        } catch (IOException e) {
            close();
            throw new ConnectionLostException("Connexion avec le serveur perdue.", e);
        } catch (ClassNotFoundException | ClassCastException e) {
            close();
            throw new ConnectionLostException("Réponse illisible du serveur.", e);
        }
    }

    private Serializable call(Action action, Serializable payload) throws ConnectionLostException, ServerException {
        Response r = send(new Request(action, payload));
        if (!r.isSuccess()) throw new ServerException(r.getMessage());
        return r.getData();
    }

    /** Variante qui retourne aussi le message de succès du serveur. */
    private Response callFull(Action action, Serializable payload) throws ConnectionLostException, ServerException {
        Response r = send(new Request(action, payload));
        if (!r.isSuccess()) throw new ServerException(r.getMessage());
        return r;
    }

    // ------------------------------------------------------------ opérations

    public Utilisateur login(String email, String password) throws ConnectionLostException, ServerException {
        Utilisateur u = (Utilisateur) call(Action.LOGIN, new String[]{email, password});
        this.user = u;
        this.email = email;
        this.password = password;
        return u;
    }

    public Utilisateur getUser() { return user; }

    @SuppressWarnings("unchecked")
    public List<Salle> listSalles() throws ConnectionLostException, ServerException {
        return (List<Salle>) call(Action.LIST_SALLES, null);
    }

    @SuppressWarnings("unchecked")
    public List<Reservation> listReservations() throws ConnectionLostException, ServerException {
        return (List<Reservation>) call(Action.LIST_RESERVATIONS, null);
    }

    @SuppressWarnings("unchecked")
    public List<Reservation> searchReservations(String keyword) throws ConnectionLostException, ServerException {
        return (List<Reservation>) call(Action.SEARCH_RESERVATIONS, keyword);
    }

    public Stats stats() throws ConnectionLostException, ServerException {
        return (Stats) call(Action.STATS, null);
    }

    /** Retourne le message du serveur (ex. « Réservation n°12 confirmée. »). */
    public String addReservation(Reservation r) throws ConnectionLostException, ServerException {
        return callFull(Action.ADD_RESERVATION, r).getMessage();
    }

    public void updateReservation(Reservation r) throws ConnectionLostException, ServerException {
        call(Action.UPDATE_RESERVATION, r);
    }

    public void cancelReservation(int id) throws ConnectionLostException, ServerException {
        call(Action.CANCEL_RESERVATION, id);
    }

    public void deleteReservation(int id) throws ConnectionLostException, ServerException {
        call(Action.DELETE_RESERVATION, id);
    }

    public void addSalle(Salle s) throws ConnectionLostException, ServerException {
        call(Action.ADD_SALLE, s);
    }

    public void updateSalle(Salle s) throws ConnectionLostException, ServerException {
        call(Action.UPDATE_SALLE, s);
    }

    public void deleteSalle(int id) throws ConnectionLostException, ServerException {
        call(Action.DELETE_SALLE, id);
    }

    /** Écrit un évènement dans logs.txt côté serveur (ex. EXPORT_CSV). */
    public void logEvent(String operation) throws ConnectionLostException, ServerException {
        call(Action.LOG_EVENT, operation);
    }

    public void logout() {
        try { send(new Request(Action.LOGOUT)); } catch (ConnectionLostException ignored) { }
        user = null;
        email = null;
        password = null;
        close();
    }
}
