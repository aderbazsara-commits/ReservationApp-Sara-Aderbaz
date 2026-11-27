package reservation.ui;

import javax.swing.SwingUtilities;

/** Point d'entrée du client Swing. */
public class ClientApp {
    public static void main(String[] args) {
        Ui.installLookAndFeel();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
