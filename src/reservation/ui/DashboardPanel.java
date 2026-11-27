package reservation.ui;

import reservation.model.Statistiques;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** Tableau de bord : statistiques des réservations et des salles + histogramme par salle. */
public class DashboardPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final String[] titres = {"Réservations (total)", "Confirmées", "Annulées", "Aujourd'hui", "Salles (total)", "Salles disponibles"};
    private final Color[] couleurs = {new Color(41, 98, 168), new Color(39, 139, 78), new Color(190, 60, 60),
            new Color(214, 130, 20), new Color(100, 70, 160), new Color(20, 140, 150)};
    private final JLabel[] valeurs = new JLabel[6];
    private final BarChart chart = new BarChart();

    public DashboardPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel cartes = new JPanel(new GridLayout(2, 3, 12, 12));
        for (int i = 0; i < 6; i++) {
            JPanel carte = new JPanel(new BorderLayout());
            carte.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 6, 0, 0, couleurs[i]),
                    BorderFactory.createEmptyBorder(12, 14, 12, 14)));
            carte.setBackground(new Color(245, 247, 250));
            JLabel t = new JLabel(titres[i]);
            valeurs[i] = new JLabel("-");
            valeurs[i].setFont(valeurs[i].getFont().deriveFont(Font.BOLD, 28f));
            valeurs[i].setForeground(couleurs[i]);
            carte.add(t, BorderLayout.NORTH);
            carte.add(valeurs[i], BorderLayout.CENTER);
            cartes.add(carte);
        }

        JButton btn = Ui.button("Actualiser");
        btn.addActionListener(e -> refresh());
        JPanel haut = new JPanel(new BorderLayout(0, 10));
        JPanel entete = new JPanel(new BorderLayout());
        JLabel titre = new JLabel("Tableau de bord");
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 18f));
        entete.add(titre, BorderLayout.WEST);
        entete.add(btn, BorderLayout.EAST);
        haut.add(entete, BorderLayout.NORTH);
        haut.add(cartes, BorderLayout.CENTER);

        add(haut, BorderLayout.NORTH);
        add(chart, BorderLayout.CENTER);
    }

    public void refresh() {
        AsyncTask.run(() -> AppContext.client.getStatistiques(), this::afficher, e -> Ui.error(this, e));
    }

    private void afficher(Statistiques s) {
        int[] v = {s.totalReservations, s.confirmees, s.annulees, s.aujourdhui, s.totalSalles, s.sallesDisponibles};
        for (int i = 0; i < 6; i++) valeurs[i].setText(String.valueOf(v[i]));
        chart.setData(s.parSalle);
    }

    /** Histogramme simple dessiné avec Graphics2D. */
    private static class BarChart extends JPanel {
        private static final long serialVersionUID = 1L;
        private Map<String, Integer> data = new LinkedHashMap<>();

        BarChart() {
            setPreferredSize(new Dimension(400, 260));
            setBorder(BorderFactory.createTitledBorder("Réservations confirmées par salle"));
        }

        void setData(Map<String, Integer> d) {
            this.data = d;
            repaint();
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int left = 30, right = 20, top = 35, bottom = 45;
            if (data.isEmpty()) {
                g.drawString("Aucune donnée", left, h / 2);
                g.dispose();
                return;
            }
            int max = 1;
            for (int v : data.values()) max = Math.max(max, v);
            int n = data.size();
            int slot = (w - left - right) / n;
            int barW = Math.max(10, Math.min(70, slot * 2 / 3));
            int base = h - bottom;
            int chartH = base - top;
            g.setColor(Color.GRAY);
            g.drawLine(left, base, w - right, base);
            FontMetrics fm = g.getFontMetrics();
            int i = 0;
            for (Map.Entry<String, Integer> e : data.entrySet()) {
                int bh = (int) Math.round((double) e.getValue() / max * chartH);
                int x = left + i * slot + (slot - barW) / 2;
                g.setColor(new Color(52, 120, 198));
                g.fillRoundRect(x, base - bh, barW, Math.max(bh, 2), 6, 6);
                g.setColor(Color.DARK_GRAY);
                String val = String.valueOf(e.getValue());
                g.drawString(val, x + (barW - fm.stringWidth(val)) / 2, base - bh - 5);
                String nom = e.getKey();
                while (nom.length() > 3 && fm.stringWidth(nom) > slot - 4) nom = nom.substring(0, nom.length() - 2) + "…";
                g.drawString(nom, left + i * slot + (slot - fm.stringWidth(nom)) / 2, base + 18);
                i++;
            }
            g.dispose();
        }
    }
}
