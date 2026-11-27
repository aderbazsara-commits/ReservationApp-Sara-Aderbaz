package reservation.service;

import reservation.db.ReservationDAO;
import reservation.model.Reservation;
import reservation.model.Utilisateur;

import java.sql.SQLException;
import java.time.LocalDate;

/**
 * Logique métier des réservations. Toutes les écritures sont synchronisées (verrou unique côté serveur),
 * en plus de la transaction + verrou de ligne + trigger au niveau de la base.
 */
public class ReservationService {
    private static final Object LOCK = new Object();
    private final ReservationDAO dao = new ReservationDAO();

    private void valider(Reservation r) throws BusinessException {
        if (r.getIdSalle() <= 0) throw new BusinessException("Veuillez choisir une salle.");
        if (r.getDate() == null || r.getHeureDebut() == null || r.getHeureFin() == null)
            throw new BusinessException("Date et horaires obligatoires.");
        if (!r.getHeureFin().isAfter(r.getHeureDebut()))
            throw new BusinessException("L'heure de fin doit être postérieure à l'heure de début.");
        if (r.getDate().isBefore(LocalDate.now()))
            throw new BusinessException("La date ne peut pas être dans le passé.");
    }

    private Reservation charger(int id) throws SQLException, BusinessException {
        Reservation r = dao.findById(id);
        if (r == null) throw new BusinessException("Réservation introuvable (id " + id + ").");
        return r;
    }

    private void verifierDroits(Utilisateur u, Reservation existante) throws BusinessException {
        if (!u.isAdmin() && existante.getIdUtilisateur() != u.getId())
            throw new BusinessException("Vous ne pouvez modifier que vos propres réservations.");
    }

    public Reservation ajouter(Utilisateur u, Reservation r) throws SQLException, BusinessException {
        valider(r);
        r.setIdUtilisateur(u.getId());
        synchronized (LOCK) {
            int id = dao.insert(r);
            return dao.findById(id);
        }
    }

    public Reservation modifier(Utilisateur u, Reservation r) throws SQLException, BusinessException {
        Reservation existante = charger(r.getId());
        verifierDroits(u, existante);
        if (Reservation.ANNULEE.equals(existante.getStatut()))
            throw new BusinessException("Une réservation annulée ne peut pas être modifiée.");
        valider(r);
        synchronized (LOCK) {
            dao.update(r);
            return dao.findById(r.getId());
        }
    }

    public void annuler(Utilisateur u, int id) throws SQLException, BusinessException {
        Reservation existante = charger(id);
        verifierDroits(u, existante);
        synchronized (LOCK) {
            dao.cancel(id);
        }
    }

    public void supprimer(Utilisateur u, int id) throws SQLException, BusinessException {
        Reservation existante = charger(id);
        verifierDroits(u, existante);
        synchronized (LOCK) {
            dao.delete(id);
        }
    }
}
