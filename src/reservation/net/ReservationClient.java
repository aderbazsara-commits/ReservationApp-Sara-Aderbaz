package reservation.net;

import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Statistiques;
import reservation.model.Utilisateur;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;

/** Client TCP (Socket) : échange des objets Request / Response via ObjectOutputStream / ObjectInputStream. */
public class ReservationClient {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private boolean connected;

    public synchronized void connect(String host, int port) throws IOException {
        close();
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(host, port), 5000);
            s.setSoTimeout(30000);
            out = new ObjectOutputStream(s.getOutputStream());
            out.flush();
            in = new ObjectInputStream(s.getInputStream());
            socket = s;
            connected = true;
        } catch (IOException e) {
            throw new ConnectionLostException("Impossible de joindre le serveur " + host + ":" + port + " (" + e.getMessage() + ")");
        }
    }

    public synchronized boolean isConnected() { return connected; }

    public synchronized void close() {
        connected = false;
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        socket = null;
    }

    private synchronized Response send(Request req) throws IOException {
        if (!connected) throw new ConnectionLostException("Non connecté au serveur.");
        try {
            out.writeObject(req);
            out.flush();
            out.reset();
            return (Response) in.readObject();
        } catch (IOException e) {
            close();
            throw new ConnectionLostException("Connexion avec le serveur perdue (" + e.getMessage() + ").");
        } catch (ClassNotFoundException e) {
            throw new IOException("Réponse inattendue du serveur", e);
        }
    }

    private Response call(Request req) throws IOException, ServerException {
        Response r = send(req);
        if (!r.isSuccess()) throw new ServerException(r.getMessage());
        return r;
    }

    // ---- API utilisée par l'interface et les tests

    public Utilisateur login(String email, String motDePasse) throws IOException, ServerException {
        return (Utilisateur) call(new Request(Action.LOGIN).email(email).motDePasse(motDePasse)).getData();
    }

    public void logout() throws IOException, ServerException { call(new Request(Action.LOGOUT)); }

    @SuppressWarnings("unchecked")
    public List<Salle> getSalles() throws IOException, ServerException {
        return (List<Salle>) call(new Request(Action.LIST_SALLES)).getData();
    }

    public void addSalle(Salle s) throws IOException, ServerException { call(new Request(Action.ADD_SALLE).salle(s)); }
    public void updateSalle(Salle s) throws IOException, ServerException { call(new Request(Action.UPDATE_SALLE).salle(s)); }
    public void deleteSalle(int id) throws IOException, ServerException { call(new Request(Action.DELETE_SALLE).id(id)); }

    /** motCle null ou vide = toutes les réservations. */
    @SuppressWarnings("unchecked")
    public List<Reservation> getReservations(String motCle) throws IOException, ServerException {
        Request r = (motCle == null || motCle.trim().isEmpty())
                ? new Request(Action.LIST_RESERVATIONS) : new Request(Action.SEARCH_RESERVATIONS).motCle(motCle);
        return (List<Reservation>) call(r).getData();
    }

    public Reservation addReservation(Reservation r) throws IOException, ServerException {
        return (Reservation) call(new Request(Action.ADD_RESERVATION).reservation(r)).getData();
    }

    public Reservation updateReservation(Reservation r) throws IOException, ServerException {
        return (Reservation) call(new Request(Action.UPDATE_RESERVATION).reservation(r)).getData();
    }

    public void cancelReservation(int id) throws IOException, ServerException { call(new Request(Action.CANCEL_RESERVATION).id(id)); }
    public void deleteReservation(int id) throws IOException, ServerException { call(new Request(Action.DELETE_RESERVATION).id(id)); }

    public Statistiques getStatistiques() throws IOException, ServerException {
        return (Statistiques) call(new Request(Action.GET_STATS)).getData();
    }

    /** Demande au serveur d'inscrire un évènement (ex. export CSV) dans logs.txt. */
    public void logEvent(String evenement, String resultat) throws IOException, ServerException {
        call(new Request(Action.LOG_EVENT).evenement(evenement).resultat(resultat));
    }

    /** Envoi brut (utile pour les tests : réponse même en cas d'échec). */
    public Response sendRaw(Request req) throws IOException { return send(req); }
}
