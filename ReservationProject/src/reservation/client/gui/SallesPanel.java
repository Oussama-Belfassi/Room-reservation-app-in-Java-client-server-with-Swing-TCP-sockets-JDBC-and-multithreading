package reservation.client.gui;

import reservation.client.ReservationClient;
import reservation.model.Salle;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Liste des salles. En mode administrateur : ajout, modification et suppression
 * (le serveur refuse ces opérations aux utilisateurs non-ADMIN).
 */
public class SallesPanel extends JPanel {
    private final ReservationClient client;
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Nom", "Type", "Capacité", "Disponible"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private List<Salle> salles = new ArrayList<>();

    public SallesPanel(ReservationClient client, boolean admin) {
        super(new BorderLayout(8, 8));
        this.client = client;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        if (admin) {
            JButton add = new JButton("Ajouter une salle");
            JButton edit = new JButton("Modifier");
            JButton del = new JButton("Supprimer");
            add.addActionListener(e -> add());
            edit.addActionListener(e -> edit());
            del.addActionListener(e -> delete());
            buttons.add(add);
            buttons.add(edit);
            buttons.add(del);
        } else {
            buttons.add(new JLabel("Consultation seule : la gestion des salles est réservée à l'administrateur."));
        }
        JButton refresh = new JButton("Actualiser");
        refresh.addActionListener(e -> refresh());
        buttons.add(refresh);
        add(buttons, BorderLayout.SOUTH);
    }

    public void refresh() {
        Async.run(this, client, client::listSalles, list -> {
            salles = new ArrayList<>(list);
            model.setRowCount(0);
            for (Salle s : list) {
                model.addRow(new Object[]{s.getId(), s.getNom(), s.getType(), s.getCapacite(),
                        s.isDisponible() ? "Oui" : "Non"});
            }
        });
    }

    private Salle selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez d'abord une salle.", "Aucune sélection",
                    JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return salles.get(table.convertRowIndexToModel(row));
    }

    private void add() {
        Salle s = SalleDialog.show(this, null);
        if (s == null) return;
        Async.run(this, client, () -> { client.addSalle(s); return "ok"; }, x -> refresh());
    }

    private void edit() {
        Salle sel = selected();
        if (sel == null) return;
        Salle s = SalleDialog.show(this, sel);
        if (s == null) return;
        Async.run(this, client, () -> { client.updateSalle(s); return "ok"; }, x -> refresh());
    }

    private void delete() {
        Salle sel = selected();
        if (sel == null) return;
        if (JOptionPane.showConfirmDialog(this, "Supprimer la salle « " + sel.getNom() + " » ?",
                "Confirmation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        Async.run(this, client, () -> { client.deleteSalle(sel.getId()); return "ok"; }, x -> refresh());
    }
}
