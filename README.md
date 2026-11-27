# ReservationApp

Application client/serveur de **réservation de salles** en Java : serveur multi-threads, interface graphique Swing, base de données MySQL/MariaDB via JDBC, communication par sockets.

> Projet académique réalisé en Java. Il met en pratique la programmation réseau, la concurrence, l'accès aux données et la conception d'interfaces.

## Fonctionnalités

- **Authentification** des utilisateurs (rôles administrateur et utilisateur, mots de passe hachés).
- **Gestion des réservations** : création, modification, suppression et consultation dans une `JTable`.
- **Gestion des salles** (administrateur).
- **Tableau de bord** avec statistiques et histogramme.
- **Multi-clients** : plusieurs clients connectés en même temps, un thread par client.
- **Gestion des conflits** : si plusieurs clients réservent la même salle au même horaire, un seul réussit, les autres reçoivent « Salle indisponible ».
- **Interface fluide** : toutes les opérations réseau passent par `SwingWorker`.
- **Fichiers** : journal `logs.txt`, export CSV, sauvegarde et lecture binaire.
- **Perte de connexion** : le client affiche « Connexion perdue » et revient à l'écran de connexion.

## Technologies

| Domaine | Choix |
|---|---|
| Langage | Java 11+ (JDK 17 ou 21 recommandé) |
| Interface | Swing |
| Réseau | `Socket` / `ServerSocket`, `ObjectInputStream` / `ObjectOutputStream` |
| Concurrence | Threads, `synchronized`, transactions SQL |
| Base de données | MySQL / MariaDB (JDBC, pilote MariaDB) |
| Outils | IntelliJ IDEA, XAMPP |

## Architecture

```
Client Swing  <--- Request / Response (sérialisés) --->  Serveur (port 5000)
                                                          │  1 ClientHandler (thread) par client
                                                          ▼
                                                     ReservationService  (règles métier)
                                                          ▼
                                                     DAO (JDBC)  ──►  MySQL / MariaDB
```

```
ReservationApp/
├── src/reservation/
│   ├── db/        DatabaseConnection, DAO, initialisation de la base
│   ├── model/     Utilisateur, Salle, Reservation, Statistiques
│   ├── net/       ReservationServer, ClientHandler, ReservationClient, Request, Response
│   ├── service/   ReservationService (logique métier)
│   ├── ui/        Interface Swing (connexion, tableau de bord, réservations, salles)
│   ├── util/      FileManager (logs, CSV, binaire), PasswordUtil
│   └── test/      Tests automatiques
├── lib/           Pilote JDBC (mariadb-java-client.jar)
├── database/      ReservationDB.sql (export de la base)
├── dist/          Jars exécutables, scripts de lancement, rapport de tests
└── help.txt       Guide détaillé (installation, IntelliJ, dépannage)
```

## Base de données

Base `ReservationDB`, trois tables avec clés primaires et étrangères : `Utilisateur`, `Salle`, `Reservation`.

Le serveur crée automatiquement la base, les tables et les données de démonstration au premier démarrage. Il est aussi possible d'importer `database/ReservationDB.sql`.

## Gestion de la concurrence

Quand deux clients réservent la même salle en même temps, la cohérence est garantie à trois niveaux :

1. **Côté serveur** : section `synchronized` dans le service.
2. **Transaction SQL** avec verrou de ligne (`SELECT ... FOR UPDATE`) sur la salle.
3. **Trigger SQL** qui refuse tout chevauchement, même si le code applicatif est contourné.

Le test automatique lance 8 clients simultanés : **1 succès, 7 refus**.

## Installation et lancement

### Prérequis

- JDK 11 ou supérieur (17 ou 21 recommandé)
- MySQL ou MariaDB sur `localhost:3306` (par exemple XAMPP), utilisateur `root` sans mot de passe
  (sinon modifier `dist/config.properties`)

### Avec les jars (dossier `dist/`)

1. Démarrer MySQL (XAMPP).
2. Serveur : double-clic sur `lancer_serveur.bat` (ou `lancer_serveur.sh`), ou :
   ```
   java -jar ReservationServer.jar
   ```
3. Client (autant que voulu) : `lancer_client.bat`, ou :
   ```
   java -jar ReservationClient.jar
   ```

### Avec IntelliJ IDEA

1. `File > Open` et choisir le dossier du projet.
2. Clic droit sur `src` > *Mark Directory as > Sources Root*.
3. Clic droit sur `lib/mariadb-java-client.jar` > *Add as Library…*.
4. Lancer `reservation.net.ReservationServer`, puis `reservation.ui.ClientApp`.
5. Pour plusieurs clients : *Run > Edit Configurations > Modify options > Allow multiple instances*.

Le *Working directory* doit être la racine du projet.

## Comptes de démonstration

| Rôle | Email | Mot de passe |
|---|---|---|
| Administrateur | `admin@reservation.ma` | `admin123` |
| Utilisateur | `ahmed@reservation.ma` | `user123` |

## Tests

29 tests automatiques : authentification, CRUD, 4 clients simultanés, réservations concurrentes, garantie par la base, fichiers, perte de connexion.

Lancer `reservation.test.ReservationTests` (ou `dist/lancer_tests.bat`) **serveur arrêté**, car les tests démarrent leur propre serveur sur le port 5000. Résultat : `dist/rapport_tests.txt`.

## Dépannage

- **Port 5000 occupé** : fermer l'autre instance du serveur.
- **Erreur d'authentification MySQL 8** : utiliser MariaDB/XAMPP, ou exécuter `ALTER USER 'root'@'localhost' IDENTIFIED WITH mysql_native_password BY '';`
- **`config.properties` introuvable** : lancer depuis le dossier qui le contient.

Plus de détails dans [`help.txt`](help.txt).

## Auteur

**Aderbaz Sara** : projet réalisé dans le cadre de formation fourni par Ensas module de JAVA Avancee .
