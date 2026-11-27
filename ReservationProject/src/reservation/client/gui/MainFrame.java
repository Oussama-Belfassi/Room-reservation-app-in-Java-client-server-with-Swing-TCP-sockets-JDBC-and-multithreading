package reservation.client.gui;

import reservation.client.ReservationClient;
import reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Fenêtre principale : tableau de bord, réservations, salles (administration si ADMIN). */
public class MainFrame extends JFrame {
    private final ReservationClient client;
    private final DashboardPanel dashboard;
    private final ReservationsPanel reservations;
    private final SallesPanel salles;

    public MainFrame(ReservationClient client, Utilisateur user) {
        super("Réservation de salles - " + user.getNom() + " (" + user.getRole() + ")");
        this.client = client;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1050, 620);
        setLocationRelativeTo(null);

        dashboard = new DashboardPanel(client);
        reservations = new ReservationsPanel(client, user);
        salles = new SallesPanel(client, user.isAdmin());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Tableau de bord", dashboard);
        tabs.addTab("Réservations", reservations);
        tabs.addTab(user.isAdmin() ? "Administration des salles" : "Salles", salles);
        tabs.addChangeListener(e -> {
            Component c = tabs.getSelectedComponent();
            if (c == dashboard) dashboard.refresh();
            else if (c == reservations) reservations.refresh();
            else if (c == salles) salles.refresh();
        });

        JLabel header = new JLabel("  Connecté en tant que " + user.getNom() + " <" + user.getEmail() + ">  -  rôle : " + user.getRole());
        header.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        setJMenuBar(buildMenu());
        add(header, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { quit(); }
        });

        Async.setReconnectHook(this::refreshAll);
        refreshAll();
    }

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("Fichier");
        JMenuItem refresh = new JMenuItem("Actualiser");
        refresh.addActionListener(e -> refreshAll());
        JMenuItem logout = new JMenuItem("Se déconnecter");
        logout.addActionListener(e -> logout());
        JMenuItem exit = new JMenuItem("Quitter");
        exit.addActionListener(e -> quit());
        file.add(refresh);
        file.addSeparator();
        file.add(logout);
        file.add(exit);
        bar.add(file);
        return bar;
    }

    private void refreshAll() {
        dashboard.refresh();
        reservations.refresh();
        salles.refresh();
    }

    private void logout() {
        // L'envoi du message LOGOUT est du réseau : on le fait hors EDT
        new Thread(client::logout).start();
        dispose();
        new LoginFrame().setVisible(true);
    }

    private void quit() {
        new Thread(() -> {
            client.logout();
            System.exit(0);
        }).start();
        setVisible(false);
    }
}
