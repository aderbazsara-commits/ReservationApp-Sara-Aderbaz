package reservation.net;

/** Le serveur a refusé l'opération (message métier à afficher). */
public class ServerException extends Exception {
    private static final long serialVersionUID = 1L;
    public ServerException(String message) { super(message); }
}
