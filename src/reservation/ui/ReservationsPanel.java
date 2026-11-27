package reservation.ui;

import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.util.FileManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Gestion des réservations : ajout, modification, annulation, suppression, recherche, JTable, export CSV, fichier binaire. */
public class ReservationsPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final DefaultTableModel model = Ui.readOnlyModel("ID", "Salle", "Utilisateur", "Date", "Début", "Fin", "Motif", "Statut");
    private final JTable table = Ui.table(model);
    private final JTextField tfSearch = new JTextField(18);
    private final JComboBox<Salle> cbSalle = new JComboBox<>();
    private final JTextField tfDate = new JTextField(LocalDate.now().plusDays(1).toString(), 9);
    private final JTextField tfDebut = new JTextField("09:00", 5);
    private final JTextField tfFin = new JTextField("10:00", 5);
    private final JTextField tfMotif = new JTextField(20);
    private List<Reservation> courantes = new ArrayList<>();

    public ReservationsPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // --- barre de recherche / fichiers
        JButton btnSearch = Ui.button("Rechercher");
        JButton btnAll = Ui.button("Tout afficher");
        JButton btnCsv = Ui.button("Exporter CSV");
        JButton btnSave = Ui.button("Sauvegarder (binaire)");
        JButton btnRead = Ui.button("Lire fichier binaire");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        bar.add(new JLabel("Recherche :"));
        bar.add(tfSearch);
        bar.add(btnSearch);
        bar.add(btnAll);
        bar.add(Box.createHorizontalStrut(25));
        bar.add(btnCsv);
        bar.add(btnSave);
        bar.add(btnRead);

        // --- formulaire
        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createTitledBorder("Réservation (sélectionnez une ligne pour la modifier)"));
        JPanel ligne1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        ligne1.add(new JLabel("Salle :"));
        ligne1.add(cbSalle);
        ligne1.add(new JLabel("Date (AAAA-MM-JJ) :"));
        ligne1.add(tfDate);
        ligne1.add(new JLabel("Début (HH:MM) :"));
        ligne1.add(tfDebut);
        ligne1.add(new JLabel("Fin :"));
        ligne1.add(tfFin);
        JPanel ligne2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        ligne2.add(new JLabel("Motif :"));
        tfMotif.setColumns(50);
        ligne2.add(tfMotif);
        form.add(ligne1);
        form.add(ligne2);

        JButton btnAdd = Ui.button("Ajouter");
        JButton btnUpdate = Ui.button("Modifier");
        JButton btnCancel = Ui.button("Annuler la réservation");
        JButton btnDelete = Ui.button("Supprimer");
        JButton btnClear = Ui.button("Vider le formulaire");
        JButton btnRefresh = Ui.button("Actualiser");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        actions.add(btnAdd);
        actions.add(btnUpdate);
        actions.add(btnCancel);
        actions.add(btnDelete);
        actions.add(btnClear);
        actions.add(btnRefresh);

        JPanel sud = new JPanel(new BorderLayout());
        sud.add(form, BorderLayout.NORTH);
        sud.add(actions, BorderLayout.SOUTH);

        add(bar, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(sud, BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) remplirFormulaire(); });
        btnSearch.addActionListener(e -> refresh());
        tfSearch.addActionListener(e -> refresh());
        btnAll.addActionListener(e -> { tfSearch.setText(""); refresh(); });
        btnRefresh.addActionListener(e -> refresh());
        btnClear.addActionListener(e -> { table.clearSelection(); tfMotif.setText(""); });
        btnAdd.addActionListener(e -> ajouter());
        btnUpdate.addActionListener(e -> modifier());
        btnCancel.addActionListener(e -> annuler());
        btnDelete.addActionListener(e -> supprimer());
        btnCsv.addActionListener(e -> exporterCsv());
        btnSave.addActionListener(e -> sauvegarderBinaire());
        btnRead.addActionListener(e -> lireBinaire());
    }

    // ------------------------------------------------------------------ chargement

    public void refresh() {
        String motCle = tfSearch.getText().trim();
        AsyncTask.run(() -> new Object[]{AppContext.client.getSalles(), AppContext.client.getReservations(motCle)},
                res -> {
                    @SuppressWarnings("unchecked") List<Salle> salles = (List<Salle>) res[0];
                    @SuppressWarnings("unchecked") List<Reservation> liste = (List<Reservation>) res[1];
                    afficher(salles, liste);
                }, e -> Ui.error(this, e));
    }

    private void afficher(List<Salle> salles, List<Reservation> liste) {
        Salle choisie = (Salle) cbSalle.getSelectedItem();
        cbSalle.removeAllItems();
        for (Salle s : salles) cbSalle.addItem(s);
        if (choisie != null) selectionnerSalle(choisie.getId());
        courantes = liste;
        model.setRowCount(0);
        for (Reservation r : liste) {
            model.addRow(new Object[]{r.getId(), r.getNomSalle(), r.getNomUtilisateur(), r.getDate(),
                    r.getHeureDebut(), r.getHeureFin(), r.getMotif(), r.getStatut()});
        }
    }

    private void selectionnerSalle(int idSalle) {
        for (int i = 0; i < cbSalle.getItemCount(); i++) {
            if (cbSalle.getItemAt(i).getId() == idSalle) { cbSalle.setSelectedIndex(i); return; }
        }
    }

    private Reservation reservationSelectionnee() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int id = (Integer) model.getValueAt(table.convertRowIndexToModel(row), 0);
        for (Reservation r : courantes) if (r.getId() == id) return r;
        return null;
    }

    private void remplirFormulaire() {
        Reservation r = reservationSelectionnee();
        if (r == null) return;
        selectionnerSalle(r.getIdSalle());
        tfDate.setText(String.valueOf(r.getDate()));
        tfDebut.setText(String.valueOf(r.getHeureDebut()).substring(0, 5));
        tfFin.setText(String.valueOf(r.getHeureFin()).substring(0, 5));
        tfMotif.setText(r.getMotif() == null ? "" : r.getMotif());
    }

    /** Lit et valide le formulaire. */
    private Reservation lireFormulaire() {
        Salle s = (Salle) cbSalle.getSelectedItem();
        if (s == null) throw new IllegalArgumentException("Choisissez une salle.");
        Reservation r = new Reservation();
        r.setIdSalle(s.getId());
        try {
            r.setDate(LocalDate.parse(tfDate.getText().trim()));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Date invalide : utilisez le format AAAA-MM-JJ (ex. 2026-12-15).");
        }
        try {
            r.setHeureDebut(LocalTime.parse(tfDebut.getText().trim()));
            r.setHeureFin(LocalTime.parse(tfFin.getText().trim()));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Heure invalide : utilisez le format HH:MM (ex. 09:30).");
        }
        if (!r.getHeureFin().isAfter(r.getHeureDebut()))
            throw new IllegalArgumentException("L'heure de fin doit être postérieure à l'heure de début.");
        r.setMotif(tfMotif.getText().trim());
        return r;
    }

    // ------------------------------------------------------------------ actions

    private void ajouter() {
        final Reservation r;
        try { r = lireFormulaire(); } catch (IllegalArgumentException e) { Ui.error(this, e); return; }
        AsyncTask.run(() -> AppContext.client.addReservation(r),
                saved -> { Ui.info(this, "Réservation n°" + saved.getId() + " enregistrée."); refresh(); },
                e -> Ui.error(this, e));
    }

    private void modifier() {
        Reservation sel = reservationSelectionnee();
        if (sel == null) { Ui.error(this, new IllegalArgumentException("Sélectionnez d'abord une réservation dans le tableau.")); return; }
        final Reservation r;
        try { r = lireFormulaire(); } catch (IllegalArgumentException e) { Ui.error(this, e); return; }
        r.setId(sel.getId());
        AsyncTask.run(() -> AppContext.client.updateReservation(r),
                saved -> { Ui.info(this, "Réservation n°" + saved.getId() + " modifiée."); refresh(); },
                e -> Ui.error(this, e));
    }

    private void annuler() {
        Reservation sel = reservationSelectionnee();
        if (sel == null) { Ui.error(this, new IllegalArgumentException("Sélectionnez d'abord une réservation dans le tableau.")); return; }
        if (!Ui.confirm(this, "Annuler la réservation n°" + sel.getId() + " ?")) return;
        AsyncTask.run(() -> { AppContext.client.cancelReservation(sel.getId()); return null; },
                x -> refresh(), e -> Ui.error(this, e));
    }

    private void supprimer() {
        Reservation sel = reservationSelectionnee();
        if (sel == null) { Ui.error(this, new IllegalArgumentException("Sélectionnez d'abord une réservation dans le tableau.")); return; }
        if (!Ui.confirm(this, "Supprimer définitivement la réservation n°" + sel.getId() + " ?")) return;
        AsyncTask.run(() -> { AppContext.client.deleteReservation(sel.getId()); return null; },
                x -> refresh(), e -> Ui.error(this, e));
    }

    // ------------------------------------------------------------------ fichiers

    private File choisirFichier(String nomParDefaut, boolean ouvrir) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(nomParDefaut));
        int r = ouvrir ? fc.showOpenDialog(this) : fc.showSaveDialog(this);
        return r == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }

    private void exporterCsv() {
        File f = choisirFichier("reservations.csv", false);
        if (f == null) return;
        final List<Reservation> copie = new ArrayList<>(courantes);
        AsyncTask.run(() -> {
            FileManager.exportCsv(copie, f);
            AppContext.client.logEvent("EXPORT_CSV", "SUCCES - " + f.getName() + " (" + copie.size() + " réservations)");
            return copie.size();
        }, n -> Ui.info(this, n + " réservation(s) exportée(s) dans :\n" + f.getAbsolutePath()), e -> Ui.error(this, e));
    }

    private void sauvegarderBinaire() {
        File f = choisirFichier("reservations.dat", false);
        if (f == null) return;
        final List<Reservation> copie = new ArrayList<>(courantes);
        AsyncTask.run(() -> {
            FileManager.saveBinary(copie, f);
            AppContext.client.logEvent("SAUVEGARDE_BINAIRE", "SUCCES - " + f.getName() + " (" + copie.size() + " réservations)");
            return copie.size();
        }, n -> Ui.info(this, n + " réservation(s) sauvegardée(s) (format binaire) dans :\n" + f.getAbsolutePath()), e -> Ui.error(this, e));
    }

    private void lireBinaire() {
        File f = choisirFichier("reservations.dat", true);
        if (f == null) return;
        AsyncTask.run(() -> {
            List<Reservation> l = FileManager.loadBinary(f);
            AppContext.client.logEvent("LECTURE_BINAIRE", "SUCCES - " + f.getName() + " (" + l.size() + " réservations)");
            return l;
        }, this::afficherFichierBinaire, e -> Ui.error(this, e));
    }

    private void afficherFichierBinaire(List<Reservation> liste) {
        DefaultTableModel m = Ui.readOnlyModel("ID", "Salle", "Utilisateur", "Date", "Début", "Fin", "Motif", "Statut");
        for (Reservation r : liste) {
            m.addRow(new Object[]{r.getId(), r.getNomSalle(), r.getNomUtilisateur(), r.getDate(),
                    r.getHeureDebut(), r.getHeureFin(), r.getMotif(), r.getStatut()});
        }
        JScrollPane sp = new JScrollPane(Ui.table(m));
        sp.setPreferredSize(new Dimension(800, 320));
        JOptionPane.showMessageDialog(this, sp, "Contenu du fichier binaire (" + liste.size() + " réservations)", JOptionPane.PLAIN_MESSAGE);
    }
}
