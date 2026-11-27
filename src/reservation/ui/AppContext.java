package reservation.ui;

import reservation.model.Utilisateur;
import reservation.net.ReservationClient;

/** État partagé de l'application cliente : connexion au serveur et utilisateur connecté. */
public final class AppContext {
    public static ReservationClient client = new ReservationClient();
    public static Utilisateur user;

    private AppContext() { }

    public static void reset() {
        client.close();
        client = new ReservationClient();
        user = null;
    }
}
