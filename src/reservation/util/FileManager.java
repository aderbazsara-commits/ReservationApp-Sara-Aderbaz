package reservation.util;

import reservation.model.Reservation;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Gestion des fichiers : logs.txt, export CSV, sauvegarde/lecture binaire (sérialisation). */
public final class FileManager {
    private static final Path LOG_FILE = Paths.get("logs.txt");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FileManager() { }

    /** Écrit une ligne : date | utilisateur | opération | résultat (thread-safe). */
    public static synchronized void log(String utilisateur, String operation, String resultat) {
        String ligne = LocalDateTime.now().format(FMT) + " | " + utilisateur + " | " + operation + " | " + resultat;
        System.out.println(ligne);
        try {
            Files.write(LOG_FILE, (ligne + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Impossible d'écrire dans logs.txt : " + e.getMessage());
        }
    }

    public static Path getLogFile() { return LOG_FILE; }

    /** Export CSV (séparateur ';', UTF-8 avec BOM pour une ouverture correcte dans Excel). */
    public static void exportCsv(List<Reservation> liste, File fichier) throws IOException {
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(fichier), StandardCharsets.UTF_8))) {
            pw.write('\uFEFF');
            pw.println("id;salle;utilisateur;date;heureDebut;heureFin;motif;statut");
            for (Reservation r : liste) {
                pw.println(String.join(";",
                        String.valueOf(r.getId()), csv(r.getNomSalle()), csv(r.getNomUtilisateur()),
                        String.valueOf(r.getDate()), String.valueOf(r.getHeureDebut()), String.valueOf(r.getHeureFin()),
                        csv(r.getMotif()), csv(r.getStatut())));
            }
        }
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.contains(";") || s.contains("\"") || s.contains("\n")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    /** Sauvegarde binaire de la liste (sérialisation Java). */
    public static void saveBinary(List<Reservation> liste, File fichier) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(fichier)))) {
            oos.writeObject(new ArrayList<>(liste));
        }
    }

    /** Lecture d'un fichier binaire créé par saveBinary. */
    @SuppressWarnings("unchecked")
    public static List<Reservation> loadBinary(File fichier) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(fichier)))) {
            return (List<Reservation>) ois.readObject();
        }
    }
}
