package reservation.client.gui;

import reservation.client.ReservationClient;
import reservation.model.Stats;

import javax.swing.*;
import java.awt.*;

/** Tableau de bord : statistiques des réservations et des salles. */
public class DashboardPanel extends JPanel {
    private final ReservationClient client;
    private final JLabel total = card("Réservations (total)");
    private final JLabel confirmees = card("Confirmées");
    private final JLabel annulees = card("Annulées");
    private final JLabel aujourdhui = card("Aujourd'hui");
    private final JLabel salles = card("Salles");
    private final JLabel disponibles = card("Salles disponibles");
    private final BarChartPanel chart = new BarChartPanel();
    private final JLabel updated = new JLabel(" ");

    public DashboardPanel(ReservationClient client) {
        super(new BorderLayout(10, 10));
        this.client = client;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel grid = new JPanel(new GridLayout(2, 3, 12, 12));
        for (JLabel l : new JLabel[]{total, confirmees, annulees, aujourdhui, salles, disponibles}) {
            grid.add(wrap(l));
        }

        JButton refresh = new JButton("Actualiser");
        refresh.addActionListener(e -> refresh());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(updated, BorderLayout.CENTER);
        bottom.add(refresh, BorderLayout.EAST);

        add(grid, BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    public void refresh() {
        Async.run(this, client, client::stats, s -> {
            total.setText(html(s.totalReservations, "Réservations (total)"));
            confirmees.setText(html(s.confirmees, "Confirmées"));
            annulees.setText(html(s.annulees, "Annulées"));
            aujourdhui.setText(html(s.aujourdhui, "Aujourd'hui"));
            salles.setText(html(s.totalSalles, "Salles"));
            disponibles.setText(html(s.sallesDisponibles, "Salles disponibles"));
            chart.setData(s.parSalle);
            updated.setText("  Mis à jour à " + java.time.LocalTime.now().withNano(0));
        });
    }

    private static JLabel card(String title) {
        JLabel l = new JLabel(html(0, title), SwingConstants.CENTER);
        return l;
    }

    private static String html(int value, String title) {
        return "<html><div style='text-align:center'><span style='font-size:26px'><b>" + value
                + "</b></span><br>" + title + "</div></html>";
    }

    private static JComponent wrap(JLabel l) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x9AA5B1)),
                BorderFactory.createEmptyBorder(14, 10, 14, 10)));
        p.add(l, BorderLayout.CENTER);
        return p;
    }
}
