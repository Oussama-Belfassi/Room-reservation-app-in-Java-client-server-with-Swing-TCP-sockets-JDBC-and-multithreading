package reservation.client.gui;

import reservation.model.Salle;

import javax.swing.*;
import java.awt.*;

/** Boîte de dialogue d'ajout / modification d'une salle (administrateur). */
public class SalleDialog extends JDialog {
    private final JTextField nomField = new JTextField(20);
    private final JComboBox<String> typeBox = new JComboBox<>(
            new String[]{"Cours", "Amphithéâtre", "Laboratoire", "Réunion", "Autre"});
    private final JSpinner capaciteSpinner = new JSpinner(new SpinnerNumberModel(30, 1, 1000, 1));
    private final JCheckBox disponibleBox = new JCheckBox("Disponible à la réservation", true);
    private Salle result;
    private final Salle existing;

    private SalleDialog(Window owner, Salle existing) {
        super(owner, existing == null ? "Nouvelle salle" : "Modifier la salle", ModalityType.APPLICATION_MODAL);
        this.existing = existing;
        typeBox.setEditable(true);
        if (existing != null) {
            nomField.setText(existing.getNom());
            typeBox.setSelectedItem(existing.getType());
            capaciteSpinner.setValue(existing.getCapacite());
            disponibleBox.setSelected(existing.isDisponible());
        }

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Nom", "Type", "Capacité", ""};
        JComponent[] fields = {nomField, typeBox, capaciteSpinner, disponibleBox};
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
        if (nomField.getText().isBlank()) {
            JOptionPane.showMessageDialog(this, "Le nom est obligatoire.", "Erreur", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Salle s = new Salle();
        if (existing != null) s.setId(existing.getId());
        s.setNom(nomField.getText().trim());
        s.setType(String.valueOf(typeBox.getSelectedItem()).trim());
        s.setCapacite((Integer) capaciteSpinner.getValue());
        s.setDisponible(disponibleBox.isSelected());
        result = s;
        dispose();
    }

    public static Salle show(Component parent, Salle existing) {
        SalleDialog d = new SalleDialog(SwingUtilities.getWindowAncestor(parent), existing);
        d.setVisible(true);
        return d.result;
    }
}
