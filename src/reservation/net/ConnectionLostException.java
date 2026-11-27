package reservation.net;

import java.io.IOException;

/** La connexion avec le serveur est perdue ou impossible. */
public class ConnectionLostException extends IOException {
    private static final long serialVersionUID = 1L;
    public ConnectionLostException(String message) { super(message); }
}
