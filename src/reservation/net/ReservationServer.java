package reservation.net;

import reservation.db.DatabaseInitializer;
import reservation.util.FileManager;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Serveur TCP (ServerSocket, port 5000) : un thread indépendant par client. */
public class ReservationServer {
    public static final int DEFAULT_PORT = 5000;

    private final int port;
    private ServerSocket serverSocket;
    private volatile boolean running;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();

    public ReservationServer(int port) { this.port = port; }

    /** Démarre l'écoute (bloquant jusqu'à stop()). */
    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        FileManager.log("-", "SERVEUR", "Serveur démarré sur le port " + port);
        int numero = 0;
        try {
            while (running) {
                Socket socket = serverSocket.accept();
                clients.add(socket);
                Thread t = new Thread(new ClientHandler(socket, this), "client-" + (++numero));
                t.start(); // un thread par client => plusieurs clients simultanés
            }
        } catch (SocketException e) {
            if (running) throw e; // sinon : arrêt normal
        }
    }

    /** Arrête le serveur et coupe les connexions des clients. */
    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { }
        for (Socket s : clients) {
            try { s.close(); } catch (IOException ignored) { }
        }
        clients.clear();
        FileManager.log("-", "SERVEUR", "Serveur arrêté");
    }

    void clientLeft(Socket s) { clients.remove(s); }
    public int getClientCount() { return clients.size(); }
    public boolean isRunning() { return running; }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try { port = Integer.parseInt(args[0]); } catch (NumberFormatException e) { System.err.println("Port invalide, utilisation de 5000."); }
        }
        try {
            DatabaseInitializer.init();
            FileManager.log("-", "BASE_DE_DONNEES", "ReservationDB prête");
        } catch (SQLException e) {
            System.err.println("Impossible de se connecter à la base de données : " + e.getMessage());
            System.err.println("-> Démarrez MySQL/MariaDB (XAMPP) et vérifiez config.properties (voir help.txt).");
            System.exit(1);
        }
        try {
            new ReservationServer(port).start();
        } catch (IOException e) {
            System.err.println("Erreur serveur : " + e.getMessage() + " (port " + port + " déjà utilisé ?)");
            System.exit(1);
        }
    }
}
