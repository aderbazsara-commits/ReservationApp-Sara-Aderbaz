package reservation.ui;

import reservation.model.Salle;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** Interface administrateur : ajout, modification et suppression des salles. */
public class SallesPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final DefaultTableModel model = Ui.readOnlyModel("ID", "Nom", "Type", "Capacité", "Disponible");
    private final JTable table = Ui.table(model);
    private final JTextField tfNom = new JTextField(16);
    private final JComboBox<String> cbType = new JComboBox<>(new String[]{"Cours", "Amphithéâtre", "Laboratoire", "Réunion"});
    private final JSpinner spCapacite = new JSpinner(new SpinnerNumberModel(30, 1, 1000, 1));
    private final JCheckBox chkDispo = new JCheckBox("Disponible", true);
    private List<Salle> courantes = new ArrayList<>();

    public SallesPanel() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        cbType.setEditable(true);

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        form.setBorder(BorderFactory.createTitledBorder("Salle (sélectionnez une ligne pour la modifier)"));
        form.add(new JLabel("Nom :"));
        form.add(tfNom);
        form.add(new JLabel("Type :"));
        form.add(cbType);
        form.add(new JLabel("Capacité :"));
        form.add(spCapacite);
        form.add(chkDispo);

        JButton btnAdd = Ui.button("Ajouter");
        JButton btnUpdate = Ui.button("Modifier");
        JButton btnDelete = Ui.button("Supprimer");
        JButton btnClear = Ui.button("Vider le formulaire");
        JButton btnRefresh = Ui.button("Actualiser");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        actions.add(btnAdd);
        actions.add(btnUpdate);
        actions.add(btnDelete);
        actions.add(btnClear);
        actions.add(btnRefresh);

        JPanel sud = new JPanel(new BorderLayout());
        sud.add(form, BorderLayout.NORTH);
        sud.add(actions, BorderLayout.SOUTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(sud, BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) remplir(); });
        btnRefresh.addActionListener(e -> refresh());
        btnClear.addActionListener(e -> { table.clearSelection(); tfNom.setText(""); });
        btnAdd.addActionListener(e -> ajouter());
        btnUpdate.addActionListener(e -> modifier());
        btnDelete.addActionListener(e -> supprimer());
    }

    public void refresh() {
        AsyncTask.run(() -> AppContext.client.getSalles(), liste -> {
            courantes = liste;
            model.setRowCount(0);
            for (Salle s : liste) model.addRow(new Object[]{s.getId(), s.getNom(), s.getType(), s.getCapacite(), s.isDisponible() ? "Oui" : "Non"});
        }, e -> Ui.error(this, e));
    }

    private Salle selection() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int id = (Integer) model.getValueAt(table.convertRowIndexToModel(row), 0);
        for (Salle s : courantes) if (s.getId() == id) return s;
        return null;
    }

    private void remplir() {
        Salle s = selection();
        if (s == null) return;
        tfNom.setText(s.getNom());
        cbType.setSelectedItem(s.getType());
        spCapacite.setValue(s.getCapacite());
        chkDispo.setSelected(s.isDisponible());
    }

    private Salle lire() {
        String nom = tfNom.getText().trim();
        if (nom.isEmpty()) throw new IllegalArgumentException("Le nom de la salle est obligatoire.");
        Object type = cbType.getSelectedItem();
        if (type == null || type.toString().trim().isEmpty()) throw new IllegalArgumentException("Le type est obligatoire.");
        return new Salle(0, nom, type.toString().trim(), (Integer) spCapacite.getValue(), chkDispo.isSelected());
    }

    private void ajouter() {
        final Salle s;
        try { s = lire(); } catch (IllegalArgumentException e) { Ui.error(this, e); return; }
        AsyncTask.run(() -> { AppContext.client.addSalle(s); return null; }, x -> refresh(), e -> Ui.error(this, e));
    }

    private void modifier() {
        Salle sel = selection();
        if (sel == null) { Ui.error(this, new IllegalArgumentException("Sélectionnez d'abord une salle.")); return; }
        final Salle s;
        try { s = lire(); } catch (IllegalArgumentException e) { Ui.error(this, e); return; }
        s.setId(sel.getId());
        AsyncTask.run(() -> { AppContext.client.updateSalle(s); return null; }, x -> refresh(), e -> Ui.error(this, e));
    }

    private void supprimer() {
        Salle sel = selection();
        if (sel == null) { Ui.error(this, new IllegalArgumentException("Sélectionnez d'abord une salle.")); return; }
        if (!Ui.confirm(this, "Supprimer la salle « " + sel.getNom() + " » ?\nATTENTION : ses réservations seront aussi supprimées.")) return;
        AsyncTask.run(() -> { AppContext.client.deleteSalle(sel.getId()); return null; }, x -> refresh(), e -> Ui.error(this, e));
    }
}
