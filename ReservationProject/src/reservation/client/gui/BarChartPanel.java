package reservation.client.gui;

import javax.swing.*;
import java.awt.*;
import java.util.Map;

/** Petit histogramme horizontal : nombre de réservations confirmées par salle. */
public class BarChartPanel extends JPanel {
    private Map<String, Integer> data = Map.of();

    public BarChartPanel() {
        setPreferredSize(new Dimension(400, 220));
    }

    public void setData(Map<String, Integer> data) {
        this.data = data;
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(getForeground());
        g.setFont(g.getFont().deriveFont(Font.BOLD, 13f));
        g.drawString("Réservations confirmées par salle", 10, 20);
        g.setFont(g.getFont().deriveFont(Font.PLAIN, 12f));

        if (data.isEmpty()) {
            g.drawString("Aucune donnée.", 10, 50);
            g.dispose();
            return;
        }
        int max = Math.max(1, data.values().stream().mapToInt(Integer::intValue).max().orElse(1));
        FontMetrics fm = g.getFontMetrics();
        int labelW = data.keySet().stream().mapToInt(fm::stringWidth).max().orElse(80) + 14;
        int top = 34, rowH = 28, barMaxW = Math.max(60, getWidth() - labelW - 60);
        int y = top;
        for (Map.Entry<String, Integer> e : data.entrySet()) {
            g.setColor(getForeground());
            g.drawString(e.getKey(), 10, y + 16);
            int w = (int) ((double) e.getValue() / max * barMaxW);
            g.setColor(new Color(0x2E7DD7));
            g.fillRoundRect(labelW, y + 2, Math.max(w, 2), rowH - 10, 6, 6);
            g.setColor(getForeground());
            g.drawString(String.valueOf(e.getValue()), labelW + w + 8, y + 16);
            y += rowH;
        }
        setPreferredSize(new Dimension(400, y + 10));
        g.dispose();
    }
}
