package reservation.net;

import reservation.db.ReservationDAO;
import reservation.db.SalleDAO;
import reservation.db.UtilisateurDAO;
import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Utilisateur;
import reservation.service.BusinessException;
import reservation.service.ReservationService;
import reservation.util.FileManager;

import java.io.*;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.ArrayList;

/** Un ClientHandler (donc un thread) par client connecté. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final ReservationServer server;
    private Utilisateur user; // utilisateur authentifié sur cette connexion

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();
    private final SalleDAO salleDAO = new SalleDAO();
    private final ReservationDAO reservationDAO = new ReservationDAO();
    private final ReservationService reservationService = new ReservationService();

    public ClientHandler(Socket socket, ReservationServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        String remote = String.valueOf(socket.getRemoteSocketAddress());
        FileManager.log("-", "CONNEXION", "Client connecté " + remote + " (clients actifs : " + server.getClientCount() + ")");
        try {
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
            while (true) {
                Object o = in.readObject();
                Response resp = (o instanceof Request) ? handle((Request) o) : Response.error("Requête invalide");
                out.writeObject(resp);
                out.flush();
                out.reset();
            }
        } catch (EOFException | SocketException e) {
            // le client s'est déconnecté
        } catch (IOException | ClassNotFoundException e) {
            FileManager.log("-", "ERREUR_RESEAU", e.toString());
        } finally {
            server.clientLeft(socket);
            try { socket.close(); } catch (IOException ignored) { }
            FileManager.log(user == null ? "-" : user.getEmail(), "DECONNEXION",
                    "Client déconnecté " + remote + " (clients actifs : " + server.getClientCount() + ")");
        }
    }

    private Response handle(Request req) {
        Response resp;
        try {
            resp = dispatch(req);
        } catch (BusinessException e) {
            resp = Response.error(e.getMessage());
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("23"))
                resp = Response.error("Opération refusée par la base de données (doublon ou donnée liée).");
            else
                resp = Response.error("Erreur base de données : " + e.getMessage());
        } catch (Exception e) {
            resp = Response.error("Erreur serveur : " + e);
        }
        if (req.getAction() != Action.PING && req.getAction() != Action.LOG_EVENT) {
            String qui = user != null ? user.getEmail() : (req.getEmail() != null ? req.getEmail() : "anonyme");
            FileManager.log(qui, req.getAction() + detail(req), resp.isSuccess() ? "SUCCES" : "ECHEC - " + resp.getMessage());
        }
        return resp;
    }

    private String detail(Request req) {
        Reservation r = req.getReservation();
        if (r != null) return " (salle=" + r.getIdSalle() + ", " + r.getDate() + " " + r.getHeureDebut() + "-" + r.getHeureFin() + ")";
        if (req.getId() != null) return " (id=" + req.getId() + ")";
        if (req.getSalle() != null) return " (" + req.getSalle().getNom() + ")";
        return "";
    }

    private void exigerAdmin() throws BusinessException {
        if (!user.isAdmin()) throw new BusinessException("Action réservée à l'administrateur.");
    }

    private Response dispatch(Request req) throws Exception {
        switch (req.getAction()) {
            case PING:
                return Response.ok("pong", null);
            case LOGIN:
                return login(req);
            default:
                break;
        }
        if (user == null) return Response.error("Authentification requise.");

        switch (req.getAction()) {
            case LOGOUT:
                user = null;
                return Response.ok("Déconnecté.", null);
            case LIST_SALLES:
                return Response.ok("OK", new ArrayList<>(salleDAO.findAll()));
            case ADD_SALLE: {
                exigerAdmin();
                validerSalle(req.getSalle());
                int id = salleDAO.insert(req.getSalle());
                return Response.ok("Salle ajoutée (id " + id + ").", id);
            }
            case UPDATE_SALLE: {
                exigerAdmin();
                validerSalle(req.getSalle());
                if (!salleDAO.update(req.getSalle())) throw new BusinessException("Salle introuvable.");
                return Response.ok("Salle modifiée.", null);
            }
            case DELETE_SALLE: {
                exigerAdmin();
                if (!salleDAO.delete(req.getId())) throw new BusinessException("Salle introuvable.");
                return Response.ok("Salle supprimée.", null);
            }
            case LIST_RESERVATIONS:
                return Response.ok("OK", new ArrayList<>(reservationDAO.findAll()));
            case SEARCH_RESERVATIONS:
                return Response.ok("OK", new ArrayList<>(reservationDAO.search(req.getMotCle())));
            case ADD_RESERVATION:
                return Response.ok("Réservation enregistrée.", reservationService.ajouter(user, req.getReservation()));
            case UPDATE_RESERVATION:
                return Response.ok("Réservation modifiée.", reservationService.modifier(user, req.getReservation()));
            case CANCEL_RESERVATION:
                reservationService.annuler(user, req.getId());
                return Response.ok("Réservation annulée.", null);
            case DELETE_RESERVATION:
                reservationService.supprimer(user, req.getId());
                return Response.ok("Réservation supprimée.", null);
            case GET_STATS:
                return Response.ok("OK", reservationDAO.statistiques());
            case LOG_EVENT:
                FileManager.log(user.getEmail(), req.getEvenement(), req.getResultat());
                return Response.ok("Journalisé.", null);
            default:
                return Response.error("Opération inconnue.");
        }
    }

    private Response login(Request req) throws SQLException {
        if (req.getEmail() == null || req.getMotDePasse() == null)
            return Response.error("Email et mot de passe obligatoires.");
        Utilisateur u = utilisateurDAO.authenticate(req.getEmail().trim(), req.getMotDePasse());
        if (u == null) return Response.error("Email ou mot de passe incorrect.");
        user = u;
        return Response.ok("Bienvenue " + u.getNom(), u); // sans mot de passe
    }

    private void validerSalle(Salle s) throws BusinessException {
        if (s == null || s.getNom() == null || s.getNom().trim().isEmpty()) throw new BusinessException("Le nom de la salle est obligatoire.");
        if (s.getType() == null || s.getType().trim().isEmpty()) throw new BusinessException("Le type de salle est obligatoire.");
        if (s.getCapacite() <= 0) throw new BusinessException("La capacité doit être supérieure à 0.");
        s.setNom(s.getNom().trim());
        s.setType(s.getType().trim());
    }
}
