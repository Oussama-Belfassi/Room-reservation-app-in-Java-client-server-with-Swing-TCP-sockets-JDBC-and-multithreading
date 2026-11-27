package reservation.client.gui;

import reservation.client.ReservationClient;
import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Utilisateur;
import reservation.util.BinaryStore;
import reservation.util.CsvExporter;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Gestion des réservations : ajout, modification, annulation, suppression, recherche, JTable, exports. */
public class ReservationsPanel extends JPanel {
    private static final String[] COLUMNS = {"ID", "Salle", "Utilisateur", "Date", "Début", "Fin", "Motif", "Statut"};

    private final ReservationClient client;
    private final Utilisateur user;
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextField searchField = new JTextField(18);
    private final JLabel infoLabel = new JLabel(" ");
    private final List<JButton> writeButtons = new ArrayList<>();

    private List<Reservation> shown = new ArrayList<>(); // ce que montre le tableau
    private List<Salle> salles = new ArrayList<>();
    private boolean offlineView = false;

    public ReservationsPanel(ReservationClient client, Utilisateur user) {
        super(new BorderLayout(8, 8));
        this.client = client;
        this.user = user;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        table.setAutoCreateRowSorter(true);
        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(6).setPreferredWidth(220);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                int mrow = t.convertRowIndexToModel(row);
                boolean annulee = Reservation.ANNULEE.equals(model.getValueAt(mrow, 7));
                if (!sel) c.setForeground(annulee ? Color.GRAY : t.getForeground());
                return c;
            }
        });

        add(buildSearchBar(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildButtons(), BorderLayout.SOUTH);
    }

    private JComponent buildSearchBar() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton search = new JButton("Rechercher");
        JButton all = new JButton("Tout afficher");
        search.addActionListener(e -> search());
        searchField.addActionListener(e -> search());
        all.addActionListener(e -> { searchField.setText(""); refresh(); });
        p.add(new JLabel("Recherche (salle, utilisateur, motif, date, statut) :"));
        p.add(searchField);
        p.add(search);
        p.add(all);
        p.add(infoLabel);
        return p;
    }

    private JComponent buildButtons() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton add = writeButton("Ajouter", e -> add());
        JButton edit = writeButton("Modifier", e -> edit());
        JButton cancel = writeButton("Annuler la réservation", e -> cancelSelected());
        JButton del = writeButton("Supprimer", e -> deleteSelected());
        JButton refresh = new JButton("Actualiser");
        refresh.addActionListener(e -> { searchField.setText(""); refresh(); });
        JButton csv = new JButton("Exporter CSV");
        csv.addActionListener(e -> exportCsv());
        JButton save = new JButton("Sauvegarder (binaire)");
        save.addActionListener(e -> saveBinary());
        JButton read = new JButton("Lire une sauvegarde");
        read.addActionListener(e -> readBinary());
        for (JButton b : new JButton[]{add, edit, cancel, del, refresh, csv, save, read}) p.add(b);
        return p;
    }

    private JButton writeButton(String text, java.awt.event.ActionListener l) {
        JButton b = new JButton(text);
        b.addActionListener(l);
        writeButtons.add(b);
        return b;
    }

    // ------------------------------------------------------------ données

    public void refresh() {
        Async.run(this, client, () -> new Object[]{client.listReservations(), client.listSalles()}, res -> {
            @SuppressWarnings("unchecked") List<Reservation> l = (List<Reservation>) res[0];
            @SuppressWarnings("unchecked") List<Salle> s = (List<Salle>) res[1];
            salles = s;
            setOfflineView(false);
            display(l);
            infoLabel.setText("  " + l.size() + " réservation(s)");
        });
    }

    private void search() {
        String kw = searchField.getText().trim();
        if (kw.isEmpty()) { refresh(); return; }
        Async.run(this, client, () -> client.searchReservations(kw), l -> {
            setOfflineView(false);
            display(l);
            infoLabel.setText("  " + l.size() + " résultat(s)");
        });
    }

    private void display(List<Reservation> list) {
        shown = new ArrayList<>(list);
        model.setRowCount(0);
        for (Reservation r : list) {
            model.addRow(new Object[]{r.getId(), r.getNomSalle(), r.getNomUtilisateur(), r.getDate(),
                    r.getHeureDebut(), r.getHeureFin(), r.getMotif(), r.getStatut()});
        }
    }

    private Reservation selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez d'abord une réservation dans le tableau.",
                    "Aucune sélection", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return shown.get(table.convertRowIndexToModel(row));
    }

    private void setOfflineView(boolean offline) {
        offlineView = offline;
        for (JButton b : writeButtons) b.setEnabled(!offline);
        if (!offline) infoLabel.setForeground(UIManager.getColor("Label.foreground"));
    }

    // ------------------------------------------------------------ actions CRUD

    private void add() {
        Reservation r = ReservationDialog.show(this, salles, null);
        if (r == null) return;
        Async.run(this, client, () -> client.addReservation(r), msg -> {
            JOptionPane.showMessageDialog(this, msg, "Réservation", JOptionPane.INFORMATION_MESSAGE);
            refresh();
        });
    }

    private void edit() {
        Reservation sel = selected();
        if (sel == null) return;
        if (Reservation.ANNULEE.equals(sel.getStatut())) {
            JOptionPane.showMessageDialog(this, "Une réservation annulée ne peut pas être modifiée.");
            return;
        }
        Reservation r = ReservationDialog.show(this, salles, sel);
        if (r == null) return;
        Async.run(this, client, () -> { client.updateReservation(r); return "ok"; }, x -> {
            JOptionPane.showMessageDialog(this, "Réservation modifiée.", "Réservation", JOptionPane.INFORMATION_MESSAGE);
            refresh();
        });
    }

    private void cancelSelected() {
        Reservation sel = selected();
        if (sel == null) return;
        if (JOptionPane.showConfirmDialog(this, "Annuler la réservation n°" + sel.getId() + " ?",
                "Confirmation", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Async.run(this, client, () -> { client.cancelReservation(sel.getId()); return "ok"; }, x -> refresh());
    }

    private void deleteSelected() {
        Reservation sel = selected();
        if (sel == null) return;
        if (JOptionPane.showConfirmDialog(this, "Supprimer définitivement la réservation n°" + sel.getId() + " ?",
                "Confirmation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        Async.run(this, client, () -> { client.deleteReservation(sel.getId()); return "ok"; }, x -> refresh());
    }

    // ------------------------------------------------------------ fichiers

    private File choose(String defaultName, String desc, String ext, boolean save) {
        JFileChooser fc = new JFileChooser(new File("."));
        fc.setSelectedFile(new File(defaultName));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(desc, ext));
        int r = save ? fc.showSaveDialog(this) : fc.showOpenDialog(this);
        if (r != JFileChooser.APPROVE_OPTION) return null;
        File f = fc.getSelectedFile();
        if (save && !f.getName().toLowerCase().endsWith("." + ext)) f = new File(f.getPath() + "." + ext);
        return f;
    }

    private void exportCsv() {
        File f = choose("reservations.csv", "Fichier CSV (*.csv)", "csv", true);
        if (f == null) return;
        List<Reservation> data = new ArrayList<>(shown);
        Async.run(this, client, () -> {
            CsvExporter.export(data, f.toPath());
            try { client.logEvent("EXPORT_CSV " + f.getName() + " (" + data.size() + " lignes)"); }
            catch (Exception ignored) { /* journal serveur indisponible : l'export reste valide */ }
            return data.size();
        }, n -> JOptionPane.showMessageDialog(this, n + " réservation(s) exportée(s) dans\n" + f.getAbsolutePath(),
                "Export CSV", JOptionPane.INFORMATION_MESSAGE));
    }

    private void saveBinary() {
        File f = choose("reservations.dat", "Sauvegarde binaire (*.dat)", "dat", true);
        if (f == null) return;
        List<Reservation> data = new ArrayList<>(shown);
        Async.run(this, client, () -> {
            BinaryStore.save(data, Path.of(f.getPath()));
            try { client.logEvent("SAUVEGARDE_BINAIRE " + f.getName() + " (" + data.size() + " lignes)"); }
            catch (Exception ignored) { }
            return data.size();
        }, n -> JOptionPane.showMessageDialog(this, n + " réservation(s) sauvegardée(s) (sérialisation Java) dans\n"
                + f.getAbsolutePath(), "Sauvegarde", JOptionPane.INFORMATION_MESSAGE));
    }

    private void readBinary() {
        File f = choose("reservations.dat", "Sauvegarde binaire (*.dat)", "dat", false);
        if (f == null) return;
        Async.run(this, client, () -> BinaryStore.load(Path.of(f.getPath())), list -> {
            display(list);
            setOfflineView(true);
            infoLabel.setForeground(new Color(0xB35900));
            infoLabel.setText("  Lecture du fichier " + f.getName() + " (" + list.size()
                    + " lignes) - cliquez sur Actualiser pour revenir aux données du serveur");
        });
    }
}
