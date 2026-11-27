package reservation.ui;

import reservation.net.ConnectionLostException;
import reservation.net.ServerException;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Utilitaires d'interface. */
public final class Ui {
    public static final Color PRIMARY = new Color(41, 98, 168);
    private static boolean redirection = false;

    private Ui() { }

    public static void installLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) { }
        Font f = new Font("SansSerif", Font.PLAIN, 13);
        UIManager.put("defaultFont", f);
    }

    public static DefaultTableModel readOnlyModel(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    public static JTable table(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setRowHeight(24);
        t.setAutoCreateRowSorter(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setFillsViewportHeight(true);
        return t;
    }

    public static JButton button(String texte) {
        JButton b = new JButton(texte);
        b.setFocusPainted(false);
        return b;
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Confirmation", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    /** Affiche proprement une erreur ; en cas de perte de connexion, retourne à l'écran de connexion. */
    public static void error(Component parent, Throwable e) {
        if (e instanceof ConnectionLostException) {
            connexionPerdue(parent, e.getMessage());
            return;
        }
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        boolean metier = e instanceof ServerException || e instanceof IllegalArgumentException;
        JOptionPane.showMessageDialog(parent, msg, metier ? "Opération refusée" : "Erreur",
                metier ? JOptionPane.WARNING_MESSAGE : JOptionPane.ERROR_MESSAGE);
    }

    private static void connexionPerdue(Component parent, String message) {
        if (redirection) return; // une seule alerte même si plusieurs requêtes échouent en même temps
        redirection = true;
        try {
            JOptionPane.showMessageDialog(parent, message + "\nRetour à l'écran de connexion.", "Connexion perdue", JOptionPane.ERROR_MESSAGE);
            Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
            if (w != null) w.dispose();
            AppContext.reset();
            new LoginFrame("Connexion perdue : relancez le serveur puis reconnectez-vous.").setVisible(true);
        } finally {
            redirection = false;
        }
    }
}
