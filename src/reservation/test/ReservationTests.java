package reservation.test;

import reservation.db.DatabaseConnection;
import reservation.db.DatabaseInitializer;
import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Utilisateur;
import reservation.net.*;
import reservation.util.FileManager;

import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests automatiques (section 6 du sujet). Lancer :
 *   java -cp ReservationServer.jar reservation.test.ReservationTests
 * (la base MySQL/MariaDB doit être démarrée ; le test démarre lui-même un serveur sur le port 5000).
 */
public class ReservationTests {
    private static int ok = 0, ko = 0;
    private static final int PORT = ReservationServer.DEFAULT_PORT;
    private static final LocalDate JOUR_TEST = LocalDate.now().plusYears(2).withDayOfMonth(15);
    private static final List<Integer> aNettoyer = Collections.synchronizedList(new ArrayList<>());

    static void check(String nom, boolean condition, String detail) {
        if (condition) ok++; else ko++;
        System.out.println((condition ? "  [OK]  " : "  [KO]  ") + nom + (detail == null || detail.isEmpty() ? "" : "  ->  " + detail));
    }

    static ReservationClient client(String email, String mdp) throws Exception {
        ReservationClient c = new ReservationClient();
        c.connect("localhost", PORT);
        c.login(email, mdp);
        return c;
    }

    static Reservation res(int salle, String debut, String fin, String motif) {
        Reservation r = new Reservation();
        r.setIdSalle(salle);
        r.setDate(JOUR_TEST);
        r.setHeureDebut(LocalTime.parse(debut));
        r.setHeureFin(LocalTime.parse(fin));
        r.setMotif(motif);
        return r;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== TESTS DE VALIDATION - Réservation de salles ===");
        DatabaseInitializer.init();
        ReservationServer server = new ReservationServer(PORT);
        Thread st = new Thread(() -> { try { server.start(); } catch (Exception e) { e.printStackTrace(); } }, "serveur");
        st.setDaemon(true);
        st.start();
        Thread.sleep(800);

        List<Salle> salles;
        ReservationClient a = client("admin@reservation.ma", "admin123");
        salles = a.getSalles();
        int salleLibre = salles.stream().filter(Salle::isDisponible).findFirst().get().getId();
        int salleIndispo = salles.stream().filter(s -> !s.isDisponible()).findFirst().get().getId();

        // ---------------------------------------------------------------- 1. Authentification + CRUD
        System.out.println("\n1) Authentification et opérations CRUD");
        ReservationClient anonyme = new ReservationClient();
        anonyme.connect("localhost", PORT);
        try { anonyme.login("admin@reservation.ma", "mauvais"); check("Login avec mauvais mot de passe refusé", false, ""); }
        catch (ServerException e) { check("Login avec mauvais mot de passe refusé", true, e.getMessage()); }
        try { anonyme.getSalles(); check("Opération sans authentification refusée", false, ""); }
        catch (ServerException e) { check("Opération sans authentification refusée", true, e.getMessage()); }
        Utilisateur u = anonyme.login("ahmed@reservation.ma", "user123");
        check("Login correct (rôle USER)", u != null && "USER".equals(u.getRole()) && u.getMotDePasse() == null, u.getNom());

        Reservation cree = anonyme.addReservation(res(salleLibre, "08:00", "10:00", "Test CRUD"));
        aNettoyer.add(cree.getId());
        check("CREATE : réservation ajoutée", cree.getId() > 0 && "CONFIRMEE".equals(cree.getStatut()), "id=" + cree.getId());
        check("READ : réservation retrouvée", anonyme.getReservations(null).stream().anyMatch(r -> r.getId() == cree.getId()), "");
        check("SEARCH : recherche par motif", anonyme.getReservations("Test CRUD").stream().anyMatch(r -> r.getId() == cree.getId()), "");
        Reservation maj = res(salleLibre, "08:00", "11:00", "Test CRUD modifié");
        maj.setId(cree.getId());
        Reservation apres = anonyme.updateReservation(maj);
        check("UPDATE : horaires et motif modifiés", apres.getHeureFin().equals(LocalTime.of(11, 0)) && apres.getMotif().endsWith("modifié"), apres.toString());
        try {
            ReservationClient autre = client("salma@reservation.ma", "user123");
            autre.cancelReservation(cree.getId());
            check("Un utilisateur ne peut pas annuler la réservation d'un autre", false, "");
            autre.close();
        } catch (ServerException e) { check("Un utilisateur ne peut pas annuler la réservation d'un autre", true, e.getMessage()); }
        anonyme.cancelReservation(cree.getId());
        check("CANCEL : statut ANNULEE", a.getReservations("Test CRUD").stream().anyMatch(r -> r.getId() == cree.getId() && "ANNULEE".equals(r.getStatut())), "");
        anonyme.deleteReservation(cree.getId());
        check("DELETE : réservation supprimée", a.getReservations("Test CRUD").stream().noneMatch(r -> r.getId() == cree.getId()), "");
        try { anonyme.addReservation(res(salleIndispo, "08:00", "09:00", "x")); check("Salle marquée indisponible refusée", false, ""); }
        catch (ServerException e) { check("Salle marquée indisponible refusée", true, e.getMessage()); }
        try { anonyme.addReservation(res(salleLibre, "10:00", "09:00", "x")); check("Heures incohérentes refusées", false, ""); }
        catch (ServerException e) { check("Heures incohérentes refusées", true, e.getMessage()); }
        try { anonyme.addSalle(new Salle(0, "Salle pirate", "Cours", 10, true)); check("Un USER ne peut pas ajouter de salle", false, ""); }
        catch (ServerException e) { check("Un USER ne peut pas ajouter de salle", true, e.getMessage()); }
        Salle nouvelle = new Salle(0, "Salle TEST-" + System.currentTimeMillis(), "Cours", 20, true);
        a.addSalle(nouvelle);
        Salle ajoutee = a.getSalles().stream().filter(s -> s.getNom().equals(nouvelle.getNom())).findFirst().orElse(null);
        check("ADMIN : ajout de salle", ajoutee != null, "");
        ajoutee.setCapacite(25);
        a.updateSalle(ajoutee);
        check("ADMIN : modification de salle", a.getSalles().stream().anyMatch(s -> s.getId() == ajoutee.getId() && s.getCapacite() == 25), "");
        a.deleteSalle(ajoutee.getId());
        check("ADMIN : suppression de salle", a.getSalles().stream().noneMatch(s -> s.getId() == ajoutee.getId()), "");
        anonyme.close();

        // ---------------------------------------------------------------- 2. Trois clients simultanés
        System.out.println("\n2) Au moins trois clients connectés simultanément");
        List<ReservationClient> trois = new ArrayList<>();
        trois.add(client("admin@reservation.ma", "admin123"));
        trois.add(client("ahmed@reservation.ma", "user123"));
        trois.add(client("salma@reservation.ma", "user123"));
        trois.add(client("youssef@reservation.ma", "user123"));
        check("4 clients connectés en même temps", server.getClientCount() >= 4, "clients actifs côté serveur : " + server.getClientCount());
        ExecutorService pool = Executors.newFixedThreadPool(trois.size());
        List<Future<Integer>> fs = new ArrayList<>();
        for (ReservationClient c : trois) fs.add(pool.submit(() -> {
            int n = 0;
            for (int i = 0; i < 20; i++) n += c.getReservations(null).size() >= 0 ? 1 : 0;
            return n;
        }));
        boolean tousOk = true;
        for (Future<Integer> f : fs) tousOk &= f.get() == 20;
        pool.shutdown();
        check("Chaque client exécute 20 requêtes en parallèle sans erreur", tousOk, "");
        for (ReservationClient c : trois) c.close();

        // ---------------------------------------------------------------- 3. Réservations concurrentes
        System.out.println("\n3) Réservations concurrentes (même salle, même jour, horaires qui se chevauchent)");
        int N = 8;
        List<ReservationClient> cl = new ArrayList<>();
        String[] comptes = {"ahmed@reservation.ma", "salma@reservation.ma", "youssef@reservation.ma", "admin@reservation.ma"};
        for (int i = 0; i < N; i++) cl.add(client(comptes[i % comptes.length], comptes[i % comptes.length].startsWith("admin") ? "admin123" : "user123"));
        CyclicBarrier barriere = new CyclicBarrier(N);
        ExecutorService p2 = Executors.newFixedThreadPool(N);
        AtomicInteger succes = new AtomicInteger(), refus = new AtomicInteger();
        List<String> messages = Collections.synchronizedList(new ArrayList<>());
        List<Future<?>> f2 = new ArrayList<>();
        for (int i = 0; i < N; i++) {
            final int idx = i;
            f2.add(p2.submit(() -> {
                try {
                    barriere.await();
                    // chaque client demande un créneau différent mais tous se chevauchent autour de 14h-15h
                    Reservation r = res(salleLibre, String.format("%02d:%02d", 13 + (idx % 2), 30), String.format("%02d:%02d", 14 + (idx % 2), 45), "Course " + idx);
                    Reservation sauvee = cl.get(idx).addReservation(r);
                    aNettoyer.add(sauvee.getId());
                    succes.incrementAndGet();
                } catch (ServerException e) {
                    refus.incrementAndGet();
                    messages.add(e.getMessage());
                } catch (Exception e) {
                    messages.add("ERREUR " + e);
                }
                return null;
            }));
        }
        for (Future<?> f : f2) f.get();
        p2.shutdown();
        check("Exactement UN client obtient la réservation", succes.get() == 1, "succès=" + succes.get());
        check("Les " + (N - 1) + " autres reçoivent un message d'indisponibilité", refus.get() == N - 1 && messages.stream().allMatch(m -> m.contains("indisponible")),
                "refus=" + refus.get() + " ; message : " + (messages.isEmpty() ? "-" : messages.get(0)));
        for (ReservationClient c : cl) c.close();

        // ---------------------------------------------------------------- 3b. Garantie au niveau de la base (sans passer par le serveur Java)
        System.out.println("\n3b) Garantie au niveau de la base de données (insertions SQL directes concurrentes)");
        int NB = 6;
        CyclicBarrier b2 = new CyclicBarrier(NB);
        ExecutorService p3 = Executors.newFixedThreadPool(NB);
        AtomicInteger inseres = new AtomicInteger(), rejetes = new AtomicInteger();
        List<Future<?>> f3 = new ArrayList<>();
        LocalDate autreJour = JOUR_TEST.plusDays(1);
        for (int i = 0; i < NB; i++) {
            f3.add(p3.submit(() -> {
                try (Connection c = DatabaseConnection.getConnection();
                     PreparedStatement ps = c.prepareStatement("INSERT INTO Reservation (idUtilisateur, idSalle, `date`, heureDebut, heureFin, motif) VALUES (2,?,?,'09:00:00','11:00:00','SQL direct')")) {
                    ps.setInt(1, salleLibre);
                    ps.setDate(2, java.sql.Date.valueOf(autreJour));
                    b2.await();
                    ps.executeUpdate();
                    inseres.incrementAndGet();
                } catch (SQLException e) {
                    if ("45000".equals(e.getSQLState())) rejetes.incrementAndGet();
                    else System.out.println("SQL inattendu : " + e);
                } catch (Exception e) {
                    System.out.println("Erreur : " + e);
                }
                return null;
            }));
        }
        for (Future<?> f : f3) f.get();
        p3.shutdown();
        check("Le trigger de la base laisse passer une seule insertion", inseres.get() == 1, "insérées=" + inseres.get() + ", rejetées=" + rejetes.get());
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM Reservation WHERE motif = 'SQL direct'");
        }

        // ---------------------------------------------------------------- 4. Fichiers : logs, CSV, binaire
        System.out.println("\n4) Fichiers : logs.txt, export CSV, sérialisation binaire");
        List<Reservation> toutes = a.getReservations(null);
        File csv = new File("test_export.csv");
        File bin = new File("test_reservations.dat");
        FileManager.exportCsv(toutes, csv);
        List<String> lignes = Files.readAllLines(csv.toPath());
        check("Export CSV : en-tête + une ligne par réservation", lignes.size() == toutes.size() + 1 && lignes.get(0).contains("id;salle;utilisateur"), lignes.size() + " lignes");
        FileManager.saveBinary(toutes, bin);
        List<Reservation> relues = FileManager.loadBinary(bin);
        boolean memes = relues.size() == toutes.size();
        for (int i = 0; memes && i < toutes.size(); i++) memes = relues.get(i).getId() == toutes.get(i).getId() && relues.get(i).getDate().equals(toutes.get(i).getDate());
        check("Sauvegarde binaire puis relecture identique", memes, relues.size() + " réservations relues");
        a.logEvent("EXPORT_CSV", "test_export.csv (" + toutes.size() + " lignes)");
        String logs = new String(Files.readAllBytes(FileManager.getLogFile()), "UTF-8");
        check("logs.txt contient date | utilisateur | opération | résultat",
                logs.matches("(?s).*\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2} \\| admin@reservation\\.ma \\| ADD_SALLE.*\\| SUCCES.*"), "");
        check("logs.txt contient les échecs (ex. indisponibilité)", logs.contains("ECHEC - Salle indisponible"), "");
        csv.delete(); bin.delete();

        // ---------------------------------------------------------------- 5. Perte de connexion
        System.out.println("\n5) Comportement du client en cas de perte de connexion");
        ReservationClient perdu = client("ahmed@reservation.ma", "user123");
        check("Client connecté avant la coupure", perdu.isConnected(), "");
        server.stop();
        Thread.sleep(500);
        try { perdu.getSalles(); check("Client informé de la perte de connexion", false, ""); }
        catch (ConnectionLostException e) { check("Client informé de la perte de connexion (ConnectionLostException)", true, e.getMessage()); }
        check("Le client passe à l'état « déconnecté »", !perdu.isConnected(), "");
        ReservationClient sansServeur = new ReservationClient();
        try { sansServeur.connect("localhost", PORT); check("Connexion impossible quand le serveur est arrêté", false, ""); }
        catch (ConnectionLostException e) { check("Connexion impossible quand le serveur est arrêté (message clair)", true, e.getMessage()); }

        // ---------------------------------------------------------------- nettoyage
        try (Connection c = DatabaseConnection.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM Reservation WHERE `date` >= '" + JOUR_TEST.withDayOfMonth(1) + "' AND motif LIKE 'Course %'");
            s.executeUpdate("DELETE FROM Reservation WHERE motif LIKE 'Test CRUD%'");
        }

        System.out.println("\n=== RÉSULTAT : " + ok + " tests réussis, " + ko + " échoués ===");
        System.exit(ko == 0 ? 0 : 1);
    }
}
