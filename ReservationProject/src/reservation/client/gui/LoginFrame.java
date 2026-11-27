package reservation.client.gui;

import reservation.client.ReservationClient;
import reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;

/** Fenêtre d'authentification (email + mot de passe). */
public class LoginFrame extends JFrame {
    private final JTextField hostField = new JTextField("localhost", 14);
    private final JTextField portField = new JTextField("5000", 6);
    private final JTextField emailField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JButton loginButton = new JButton("Se connecter");
    private final JLabel statusLabel = new JLabel(" ");

    public LoginFrame() {
        super("Réservation de salles - Authentification");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JLabel title = new JLabel("Gestion des réservations de salles", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        title.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(8, 24, 8, 24));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        JPanel server = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        server.add(hostField);
        server.add(new JLabel(":"));
        server.add(portField);

        addRow(form, g, 0, "Serveur", server);
        addRow(form, g, 1, "Email", emailField);
        addRow(form, g, 2, "Mot de passe", passwordField);

        statusLabel.setForeground(new Color(0xB00020));
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setBorder(BorderFactory.createEmptyBorder(4, 24, 16, 24));
        south.add(statusLabel, BorderLayout.NORTH);
        south.add(loginButton, BorderLayout.CENTER);

        add(title, BorderLayout.NORTH);
        add(form, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(loginButton);
        loginButton.addActionListener(e -> login());
        pack();
        setLocationRelativeTo(null);
        setResizable(false);
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, String label, JComponent field) {
        g.gridy = row;
        g.gridx = 0;
        g.weightx = 0;
        p.add(new JLabel(label), g);
        g.gridx = 1;
        g.weightx = 1;
        p.add(field, g);
    }

    private void login() {
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());
        if (email.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Saisissez votre email et votre mot de passe.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            statusLabel.setText("Port invalide.");
            return;
        }
        statusLabel.setText(" ");
        loginButton.setEnabled(false);
        loginButton.setText("Connexion...");
        ReservationClient client = new ReservationClient(hostField.getText().trim(), port);

        // Connexion + authentification : réseau => SwingWorker (l'interface reste réactive)
        Async.run(this, client, () -> {
            client.connect();
            return client.login(email, password);
        }, (Utilisateur u) -> {
            new MainFrame(client, u).setVisible(true);
            dispose();
        }, error -> {
            client.close();
            loginButton.setEnabled(true);
            loginButton.setText("Se connecter");
            statusLabel.setText(error.getMessage());
            passwordField.setText("");
        });
    }
}
