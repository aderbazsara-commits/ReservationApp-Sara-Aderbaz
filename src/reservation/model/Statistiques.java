package reservation.model;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Statistiques du tableau de bord. */
public class Statistiques implements Serializable {
    private static final long serialVersionUID = 1L;

    public int totalReservations;
    public int confirmees;
    public int annulees;
    public int aujourdhui;
    public int totalSalles;
    public int sallesDisponibles;
    /** Nombre de réservations confirmées par salle. */
    public Map<String, Integer> parSalle = new LinkedHashMap<>();
}
