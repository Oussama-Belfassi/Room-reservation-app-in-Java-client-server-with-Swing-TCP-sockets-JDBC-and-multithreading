package reservation.client.gui;

import reservation.client.ConnectionLostException;
import reservation.client.ReservationClient;
import reservation.client.ServerException;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Exécute les appels réseau / JDBC dans un SwingWorker pour ne jamais bloquer l'interface (EDT).
 * Gère aussi l'affichage des erreurs et la reconnexion en cas de perte de connexion.
 */
public final class Async {
    private static boolean lostDialogOpen = false;
    /** Appelé après une reconnexion réussie (ex. rafraîchir toutes les données). */
    private static Runnable reconnectHook;

    private Async() { }

    public static void setReconnectHook(Runnable r) { reconnectHook = r; }

    public static <T> void run(Component parent, ReservationClient client, Callable<T> task, Consumer<T> onSuccess) {
        run(parent, client, task, onSuccess, null);
    }

    /** @param onError si non null, remplace l'affichage standard des erreurs */
    public static <T> void run(Component parent, ReservationClient client, Callable<T> task,
                               Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        if (w != null) w.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); } // hors EDT

            @Override protected void done() { // de retour dans l'EDT
                if (w != null) w.setCursor(Cursor.getDefaultCursor());
                try {
                    onSuccess.accept(get());
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (onError != null) onError.accept(cause);
                    else handleFailure(parent, client, cause);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    public static void handleFailure(Component parent, ReservationClient client, Throwable t) {
        if (t instanceof ConnectionLostException) {
            showConnectionLost(parent, client, t.getMessage());
        } else if (t instanceof ServerException) {
            JOptionPane.showMessageDialog(parent, t.getMessage(), "Information", JOptionPane.WARNING_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(parent, "Erreur inattendue : " + t, "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void showConnectionLost(Component parent, ReservationClient client, String detail) {
        if (lostDialogOpen) return; // une seule fenêtre même si plusieurs requêtes échouent
        lostDialogOpen = true;
        int choice = JOptionPane.showOptionDialog(parent,
                "La connexion avec le serveur a été perdue.\n" + detail
                        + "\n\nVoulez-vous essayer de vous reconnecter ?",
                "Connexion perdue", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null,
                new String[]{"Reconnecter", "Fermer"}, "Reconnecter");
        lostDialogOpen = false;
        if (choice != 0) return;
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception { client.reconnect(); return null; }

            @Override protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(parent, "Reconnexion réussie.", "Connexion", JOptionPane.INFORMATION_MESSAGE);
                    if (reconnectHook != null) reconnectHook.run();
                } catch (ExecutionException e) {
                    handleFailure(parent, client, e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }
}
