package reservation.net;

import reservation.model.Reservation;
import reservation.model.Salle;

import java.io.Serializable;

/** Requête envoyée par le client (sérialisée avec ObjectOutputStream). */
public class Request implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Action action;
    private String email;
    private String motDePasse;
    private String motCle;
    private Integer id;
    private Reservation reservation;
    private Salle salle;
    private String evenement;
    private String resultat;

    public Request(Action action) { this.action = action; }

    public Action getAction() { return action; }
    public String getEmail() { return email; }
    public Request email(String v) { this.email = v; return this; }
    public String getMotDePasse() { return motDePasse; }
    public Request motDePasse(String v) { this.motDePasse = v; return this; }
    public String getMotCle() { return motCle; }
    public Request motCle(String v) { this.motCle = v; return this; }
    public Integer getId() { return id; }
    public Request id(Integer v) { this.id = v; return this; }
    public Reservation getReservation() { return reservation; }
    public Request reservation(Reservation v) { this.reservation = v; return this; }
    public Salle getSalle() { return salle; }
    public Request salle(Salle v) { this.salle = v; return this; }
    public String getEvenement() { return evenement; }
    public Request evenement(String v) { this.evenement = v; return this; }
    public String getResultat() { return resultat; }
    public Request resultat(String v) { this.resultat = v; return this; }
}
