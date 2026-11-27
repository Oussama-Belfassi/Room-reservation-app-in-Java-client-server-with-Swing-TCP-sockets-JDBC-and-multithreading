package reservation.server;

import reservation.db.DatabaseConnection;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serveur TCP (port 5000 par défaut). Chaque client connecté est confié à un ClientHandler
 * exécuté dans un thread indépendant : plusieurs clients sont gérés simultanément.
 *
 * Usage : java -jar ReservationServer.jar [--init-db [chemin.sql]] [--port N]
 */
public class ReservationServer {
    public static final int DEFAULT_PORT = 5000;

    private final int port;
    private ServerSocket serverSocket;
    private volatile boolean running;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();

    public ReservationServer(int port) { this.port = port; }

    /** Démarre l'écoute dans un thread de fond et rend la main. */
    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        Thread acceptor = new Thread(this::acceptLoop, "acceptor-" + port);
        acceptor.start();
        ActivityLogger.log(null, "DEMARRAGE", "Serveur en écoute sur le port " + port);
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = serverSocket.accept();
                clients.add(s);
                Thread t = new Thread(() -> {
                    try { new ClientHandler(s).run(); } finally { clients.remove(s); }
                }, "client-" + s.getRemoteSocketAddress());
                t.start();
            } catch (IOException e) {
                if (running) System.err.println("Erreur accept : " + e.getMessage());
            }
        }
    }

    /** Arrête l'écoute ET coupe les clients connectés (utile pour tester la perte de connexion). */
    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { }
        for (Socket s : clients) {
            try { s.close(); } catch (IOException ignored) { }
        }
        clients.clear();
        ActivityLogger.log(null, "ARRET", "Serveur arrêté (port " + port + ")");
    }

    public static void main(String[] args) throws Exception {
        int port = DEFAULT_PORT;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--port") && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            } else if (args[i].equals("--init-db")) {
                Path script = Path.of(i + 1 < args.length && !args[i + 1].startsWith("--")
                        ? args[++i] : "sql/reservationdb.sql");
                System.out.println("Création de ReservationDB depuis " + script + " ...");
                DatabaseConnection.runScript(script);
                System.out.println("Base initialisée.");
            }
        }
        System.out.println("Base de données : " + DatabaseConnection.getUrl());
        new ReservationServer(port).start();
    }
}
