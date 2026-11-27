package reservation.ui;

import reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;

/** Fenêtre d'authentification (email, mot de passe). */
public class LoginFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private final JTextField tfEmail = new JTextField("admin@reservation.ma", 20);
    private final JPasswordField pfPass = new JPasswordField(20);
    private final JTextField tfHost = new JTextField("localhost", 10);
    private final JTextField tfPort = new JTextField("5000", 5);
    private final JButton btnLogin = Ui.button("Se connecter");
    private final JLabel lblStatus = new JLabel(" ");

    public LoginFrame() { this(null); }

    public LoginFrame(String message) {
        super("Réservation de salles - Authentification");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel header = new JPanel();
        header.setBackground(Ui.PRIMARY);
        JLabel titre = new JLabel("Réservation de salles");
        titre.setForeground(Color.WHITE);
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 20f));
        titre.setBorder(BorderFactory.createEmptyBorder(14, 10, 14, 10));
        header.add(titre);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(15, 25, 5, 25));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 5, 5, 5);
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0; g.gridy = 0; form.add(new JLabel("Email :"), g);
        g.gridx = 1; g.gridwidth = 3; g.fill = GridBagConstraints.HORIZONTAL; form.add(tfEmail, g);
        g.gridx = 0; g.gridy = 1; g.gridwidth = 1; g.fill = GridBagConstraints.NONE; form.add(new JLabel("Mot de passe :"), g);
        g.gridx = 1; g.gridwidth = 3; g.fill = GridBagConstraints.HORIZONTAL; form.add(pfPass, g);
        g.gridx = 0; g.gridy = 2; g.gridwidth = 1; g.fill = GridBagConstraints.NONE; form.add(new JLabel("Serveur :"), g);
        g.gridx = 1; form.add(tfHost, g);
        g.gridx = 2; form.add(new JLabel("Port :"), g);
        g.gridx = 3; form.add(tfPort, g);
        g.gridx = 0; g.gridy = 3; g.gridwidth = 4; g.fill = GridBagConstraints.HORIZONTAL;
        btnLogin.setBackground(Ui.PRIMARY);
        btnLogin.setForeground(Color.WHITE);
        form.add(btnLogin, g);
        g.gridy = 4;
        lblStatus.setForeground(new Color(180, 30, 30));
        lblStatus.setHorizontalAlignment(SwingConstants.CENTER);
        form.add(lblStatus, g);

        setLayout(new BorderLayout());
        add(header, BorderLayout.NORTH);
        add(form, BorderLayout.CENTER);
        if (message != null) lblStatus.setText("<html><center>" + message + "</center></html>");

        getRootPane().setDefaultButton(btnLogin);
        btnLogin.addActionListener(e -> seConnecter());
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    private void seConnecter() {
        String email = tfEmail.getText().trim();
        String pass = new String(pfPass.getPassword());
        if (email.isEmpty() || pass.isEmpty()) {
            lblStatus.setText("Saisissez l'email et le mot de passe.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(tfPort.getText().trim());
        } catch (NumberFormatException ex) {
            lblStatus.setText("Port invalide.");
            return;
        }
        String host = tfHost.getText().trim();
        btnLogin.setEnabled(false);
        lblStatus.setForeground(Color.DARK_GRAY);
        lblStatus.setText("Connexion en cours...");

        // Réseau + JDBC côté serveur : jamais dans le thread Swing
        AsyncTask.run(() -> {
            AppContext.client.connect(host, port);
            return AppContext.client.login(email, pass);
        }, (Utilisateur u) -> {
            AppContext.user = u;
            new MainFrame(u).setVisible(true);
            dispose();
        }, err -> {
            btnLogin.setEnabled(true);
            lblStatus.setForeground(new Color(180, 30, 30));
            lblStatus.setText("<html><center>" + (err.getMessage() == null ? err.toString() : err.getMessage()) + "</center></html>");
            pfPass.setText("");
            AppContext.client.close();
        });
    }
}
