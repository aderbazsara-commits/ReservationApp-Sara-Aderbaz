package reservation.ui;

import reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** Fenêtre principale : tableau de bord, réservations et (admin) gestion des salles. */
public class MainFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private final DashboardPanel dashboard = new DashboardPanel();
    private final ReservationsPanel reservations = new ReservationsPanel();
    private SallesPanel salles;

    public MainFrame(Utilisateur u) {
        super("Réservation de salles - " + u.getNom() + " (" + u.getRole() + ")");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1050, 680);
        setLocationRelativeTo(null);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Ui.PRIMARY);
        top.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));
        JLabel lbl = new JLabel("Connecté : " + u.getNom() + "  |  " + u.getEmail() + "  |  rôle : " + u.getRole());
        lbl.setForeground(Color.WHITE);
        JButton btnLogout = Ui.button("Déconnexion");
        top.add(lbl, BorderLayout.WEST);
        top.add(btnLogout, BorderLayout.EAST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Tableau de bord", dashboard);
        tabs.addTab("Réservations", reservations);
        if (u.isAdmin()) {
            salles = new SallesPanel();
            tabs.addTab("Administration des salles", salles);
        }
        tabs.addChangeListener(e -> {
            Component c = tabs.getSelectedComponent();
            if (c == dashboard) dashboard.refresh();
            else if (c == reservations) reservations.refresh();
            else if (c == salles) salles.refresh();
        });

        setLayout(new BorderLayout());
        add(top, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);

        btnLogout.addActionListener(e -> {
            btnLogout.setEnabled(false);
            AsyncTask.run(() -> { AppContext.client.logout(); return null; }, x -> retourConnexion(), x -> retourConnexion());
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { AppContext.client.close(); }
        });
        dashboard.refresh();
    }

    private void retourConnexion() {
        AppContext.reset();
        dispose();
        new LoginFrame().setVisible(true);
    }
}
