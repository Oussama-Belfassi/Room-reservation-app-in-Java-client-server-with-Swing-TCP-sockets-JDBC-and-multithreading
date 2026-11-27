package reservation.client.gui;

import reservation.model.Reservation;
import reservation.model.Salle;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/** Boîte de dialogue d'ajout / modification d'une réservation. */
public class ReservationDialog extends JDialog {
    private final JComboBox<Salle> salleBox = new JComboBox<>();
    private final JSpinner dateSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.DAY_OF_MONTH));
    private final JSpinner debutSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE));
    private final JSpinner finSpinner = new JSpinner(new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE));
    private final JTextField motifField = new JTextField(24);
    private Reservation result;
    private final Reservation existing;

    private ReservationDialog(Window owner, List<Salle> salles, Reservation existing) {
        super(owner, existing == null ? "Nouvelle réservation" : "Modifier la réservation n°" + existing.getId(),
                ModalityType.APPLICATION_MODAL);
        this.existing = existing;

        for (Salle s : salles) {
            if (s.isDisponible() || (existing != null && s.getId() == existing.getIdSalle())) salleBox.addItem(s);
        }
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));
        debutSpinner.setEditor(new JSpinner.DateEditor(debutSpinner, "HH:mm"));
        finSpinner.setEditor(new JSpinner.DateEditor(finSpinner, "HH:mm"));

        LocalDate d = LocalDate.now().plusDays(1);
        LocalTime t1 = LocalTime.of(9, 0), t2 = LocalTime.of(10, 0);
        if (existing != null) {
            d = existing.getDate();
            t1 = existing.getHeureDebut();
            t2 = existing.getHeureFin();
            motifField.setText(existing.getMotif());
            for (int i = 0; i < salleBox.getItemCount(); i++) {
                if (salleBox.getItemAt(i).getId() == existing.getIdSalle()) salleBox.setSelectedIndex(i);
            }
        }
        dateSpinner.setValue(toDate(d, LocalTime.NOON));
        debutSpinner.setValue(toDate(LocalDate.now(), t1));
        finSpinner.setValue(toDate(LocalDate.now(), t2));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Salle", "Date", "Heure de début", "Heure de fin", "Motif"};
        JComponent[] fields = {salleBox, dateSpinner, debutSpinner, finSpinner, motifField};
        for (int i = 0; i < labels.length; i++) {
            g.gridy = i;
            g.gridx = 0;
            g.weightx = 0;
            form.add(new JLabel(labels[i]), g);
            g.gridx = 1;
            g.weightx = 1;
            form.add(fields[i], g);
        }

        JButton ok = new JButton("Enregistrer");
        JButton cancel = new JButton("Annuler");
        ok.addActionListener(e -> onOk());
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancel);
        buttons.add(ok);

        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
        pack();
        setLocationRelativeTo(owner);
    }

    private void onOk() {
        if (salleBox.getSelectedItem() == null) {
            JOptionPane.showMessageDialog(this, "Aucune salle disponible.", "Erreur", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (motifField.getText().isBlank()) {
            JOptionPane.showMessageDialog(this, "Le motif est obligatoire.", "Erreur", JOptionPane.WARNING_MESSAGE);
            return;
        }
        LocalTime debut = toTime(debutSpinner), fin = toTime(finSpinner);
        if (!debut.isBefore(fin)) {
            JOptionPane.showMessageDialog(this, "L'heure de début doit être avant l'heure de fin.",
                    "Erreur", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Reservation r = new Reservation();
        if (existing != null) {
            r.setId(existing.getId());
            r.setIdUtilisateur(existing.getIdUtilisateur());
        }
        r.setIdSalle(((Salle) salleBox.getSelectedItem()).getId());
        r.setDate(((Date) dateSpinner.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        r.setHeureDebut(debut);
        r.setHeureFin(fin);
        r.setMotif(motifField.getText().trim());
        result = r;
        dispose();
    }

    private static Date toDate(LocalDate d, LocalTime t) {
        return Date.from(LocalDateTime.of(d, t).atZone(ZoneId.systemDefault()).toInstant());
    }

    private static LocalTime toTime(JSpinner s) {
        return ((Date) s.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0);
    }

    /** Affiche la boîte de dialogue ; retourne null si l'utilisateur annule. */
    public static Reservation show(Component parent, List<Salle> salles, Reservation existing) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        ReservationDialog d = new ReservationDialog(owner, salles, existing);
        d.setVisible(true);
        return d.result;
    }
}
