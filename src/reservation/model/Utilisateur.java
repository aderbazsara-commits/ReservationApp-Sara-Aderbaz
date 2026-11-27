package reservation.model;

import java.io.Serializable;

/** Table Utilisateur : id, nom, email, motDePasse, role. */
public class Utilisateur implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final String ADMIN = "ADMIN";
    public static final String USER = "USER";

    private int id;
    private String nom;
    private String email;
    private String motDePasse; // jamais renvoyé au client (null)
    private String role;

    public Utilisateur() { }

    public Utilisateur(int id, String nom, String email, String role) {
        this.id = id; this.nom = nom; this.email = email; this.role = role;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getMotDePasse() { return motDePasse; }
    public void setMotDePasse(String motDePasse) { this.motDePasse = motDePasse; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public boolean isAdmin() { return ADMIN.equals(role); }

    @Override public String toString() { return nom + " <" + email + ">"; }
}
