# Gestion des réservations de salles — Java avancée

Application **client / serveur** en Java : Swing, Threads, sockets TCP, sérialisation, JDBC et gestion de fichiers.
Devoir surveillé — 4ᵉ année Cycle Ingénieur.

```
┌────────────────────┐   TCP :5000    ┌───────────────────────┐   JDBC   ┌───────────────┐
│ ReservationClient  │ ─────────────► │ ReservationServer     │ ───────► │ ReservationDB │
│ (Swing + Socket)   │  Request /     │  └ 1 thread ClientHandler│       │ (MySQL/MariaDB)│
│ ObjectStreams      │ ◄───────────── │    par client connecté │         └───────────────┘
└────────────────────┘   Response     └───────────────────────┘
                                          └─► logs.txt
```

## 1. Contenu du dossier

| Élément | Rôle |
|---|---|
| `dist/ReservationServer.jar` | Le **serveur** (port 5000) |
| `dist/ReservationClient.jar` | Le **client** graphique Swing |
| `lib/mariadb-java-client.jar` | Driver JDBC (compatible MySQL et MariaDB) |
| `sql/reservationdb.sql` | Script de **création** de la base (tables, clés, données de test) |
| `sql/ReservationDB_export.sql` | **Exportation** de la base (`mysqldump`) avec ses données |
| `config/db.properties` | Paramètres de connexion à la base (url, utilisateur, mot de passe) |
| `src/` | Code source Java |
| `tests/test-results.txt` | Résultat des tests automatiques (44/44 réussis) |
| `tests/logs-test.txt` | Exemple de fichier `logs.txt` produit pendant les tests |
| `docs/` | Captures d'écran de l'application |
| `build.*`, `run-server.*`, `run-client.*`, `run-tests.*` | Scripts (`.sh` Linux/macOS, `.bat` Windows) |

## 2. Prérequis

- **Java 17 ou plus** (développé et testé avec Java 21) : `java -version`
- **MySQL 8 ou MariaDB 10** (XAMPP / WAMP / MySQL Workbench conviennent)

## 3. Installation de la base de données

Démarrez MySQL (ex. bouton *Start* de MySQL dans XAMPP), puis choisissez **une** méthode :

**A. Automatique (le plus simple)** — le serveur exécute `sql/reservationdb.sql` :
```
run-server.bat --init-db        (Windows)
./run-server.sh --init-db       (Linux / macOS)
```

**B. phpMyAdmin** : onglet *Importer* → choisir `sql/reservationdb.sql` (ou `sql/ReservationDB_export.sql`) → *Exécuter*.

**C. Ligne de commande** :
```
mysql -u root -p < sql/reservationdb.sql
```

> `reservationdb.sql` **supprime et recrée** les tables (retour à l'état initial).
> `ReservationDB_export.sql` est l'exportation complète (`mysqldump`) : à utiliser pour restaurer la base telle que livrée.

### Configurer la connexion
Éditez `config/db.properties` si votre MySQL n'est pas en `root` / mot de passe vide (valeurs par défaut XAMPP) :
```properties
db.url=jdbc:mariadb://localhost:3306/ReservationDB
db.user=root
db.password=
```

## 4. Lancer l'application

1. **Serveur** : `run-server.bat` (ou `./run-server.sh`, ou `java -jar dist/ReservationServer.jar`)
   Option : `--port 5001` pour changer de port. Laissez cette fenêtre ouverte.
2. **Client(s)** : `run-client.bat` (ou `./run-client.sh`, ou `java -jar dist/ReservationClient.jar`)
   Vous pouvez lancer **plusieurs clients** en même temps (plusieurs fenêtres / plusieurs PC : saisir l'IP du serveur dans le champ *Serveur*).

> Lancez les scripts depuis le dossier du projet : le programme lit `config/db.properties` et crée `logs.txt` dans le dossier courant.

### Comptes de test
| Email | Mot de passe | Rôle |
|---|---|---|
| `admin@ecole.ma` | `admin123` | ADMIN |
| `ahmed@ecole.ma` | `user123` | USER |
| `salma@ecole.ma` | `user123` | USER |
| `youssef@ecole.ma` | `user123` | USER |

Les mots de passe sont stockés **hachés (SHA-256)** dans la base.

## 5. Utilisation de l'interface

1. **Authentification** : serveur (`localhost` / `5000`), email, mot de passe.
2. **Tableau de bord** : nombre de réservations (total, confirmées, annulées, du jour), nombre de salles (total, disponibles) et histogramme des réservations par salle.
3. **Réservations** (tableau `JTable`, triable en cliquant sur les colonnes ; annulées en grisé) :
   - **Ajouter** : salle, date, heure de début/fin, motif.
   - **Modifier** / **Annuler la réservation** / **Supprimer** : sélectionner une ligne d'abord.
     Un utilisateur ne peut agir que sur **ses** réservations ; l'administrateur sur toutes.
   - **Rechercher** : par salle, utilisateur, motif, date ou statut. *Tout afficher* réinitialise.
   - **Exporter CSV** : enregistre le tableau affiché (séparateur `;`, ouvrable dans Excel).
   - **Sauvegarder (binaire)** : sérialisation Java dans un fichier `.dat`.
   - **Lire une sauvegarde** : relit un `.dat` et l'affiche (mode lecture seule ; *Actualiser* revient aux données du serveur).
4. **Salles** (utilisateur) : consultation. **Administration des salles** (ADMIN) : ajouter, modifier, supprimer.
   Une salle ayant des réservations ne peut pas être supprimée ; une salle « non disponible » n'est pas réservable.

Aucune opération réseau ou JDBC ne s'exécute dans le thread graphique : tout passe par un `SwingWorker` (classe `Async`) — l'interface ne se fige jamais.
En cas de **perte de connexion**, une fenêtre propose *Reconnecter* ; la reconnexion se ré-authentifie automatiquement et rafraîchit les données.

## 6. Fichiers générés

| Fichier | Contenu |
|---|---|
| `logs.txt` (créé par le serveur) | `date | utilisateur | opération | résultat` pour chaque opération |
| `*.csv` | Export des réservations |
| `*.dat` | Sauvegarde binaire (sérialisation Java) |

Exemple de ligne de `logs.txt` :
```
2026-11-27 11:00:36 | ahmed@ecole.ma | ADD_RESERVATION | ECHEC - Salle indisponible : elle est déjà réservée le 2028-01-03 de 10:00 à 12:00.
```

## 7. Architecture et choix techniques

| Package | Contenu |
|---|---|
| `reservation.model` | `Utilisateur`, `Salle`, `Reservation`, `Stats` (tous `Serializable`) |
| `reservation.protocol` | `Request` et `Response` (`Serializable`) + énumération `Action` |
| `reservation.db` | `DatabaseConnection` + DAO JDBC (`ReservationDAO`, `SalleDAO`, `UtilisateurDAO`) |
| `reservation.server` | `ReservationServer` (`ServerSocket` port 5000), `ClientHandler` (`Runnable`), `ActivityLogger` |
| `reservation.client` | `ReservationClient` (`Socket` + `ObjectInputStream`/`ObjectOutputStream`) |
| `reservation.client.gui` | Interface Swing |
| `reservation.util` | `CsvExporter`, `BinaryStore`, `PasswordUtil`, `SerialFilter` |
| `reservation.test` | Programme de tests automatiques |

### Gestion des conflits (cas à traiter du sujet)
Deux clients réservent la même salle, le même jour, sur des horaires qui se chevauchent :

1. **Côté serveur** : les ajouts/modifications passent par un verrou commun (`synchronized`) dans `ClientHandler`.
2. **Côté base de données (garantie principale)** : `ReservationDAO` ouvre une **transaction** qui verrouille la ligne de la salle (`SELECT … FOR UPDATE`), vérifie le chevauchement
   (`heureDebut < nouvelleFin AND heureFin > nouveauDebut`, uniquement les réservations `CONFIRMEE`), puis insère et valide (`COMMIT`).
   Même sans le verrou serveur (plusieurs serveurs, accès direct), la base sérialise les transactions : un seul client obtient la réservation, les autres reçoivent
   *« Salle indisponible : elle est déjà réservée le … de … à … »*.

Les deux niveaux sont vérifiés par les tests (voir section 8).

### Sécurité (bonnes pratiques incluses)
- Requêtes SQL **préparées** (`PreparedStatement`) : pas d'injection SQL.
- Mots de passe hachés ; jamais renvoyés au client.
- Le serveur **ne fait pas confiance au client** : l'utilisateur d'une réservation est celui de la session, les droits (propriétaire / ADMIN) sont revérifiés côté serveur.
- Désérialisation filtrée (`ObjectInputFilter`) : seules les classes du projet et quelques classes standard sont acceptées.
- Limite connue : la communication TCP n'est **pas chiffrée** (hors périmètre du devoir) ; à ne pas utiliser tel quel sur un réseau non fiable.

## 8. Tests (section 6 du sujet)

```
run-tests.bat        (Windows)
./run-tests.sh       (Linux / macOS)
```
Le programme démarre son propre serveur de test (port 5055) ; seule la base doit exister. Les données de test (`TEST-…`) sont supprimées à la fin.
Le résultat est dans `tests/test-results.txt` : **44 tests réussis, 0 échec**.

| Exigence du sujet | Vérifié par |
|---|---|
| 1. Authentification + CRUD | mauvais mot de passe / email inconnu, ajout, modification, annulation, suppression, recherche, droits USER/ADMIN, CRUD des salles |
| 2. Au moins 3 clients simultanés | 3 clients connectés en même temps (`CountDownLatch`), tous servis |
| 3. Réservations concurrentes | 8 clients, même salle/créneau : **1 succès, 7 refus** ; idem avec 8 threads directement sur la base (sans verrou serveur) |
| 4. Fichiers et export CSV | format de `logs.txt`, CSV (en-tête, échappement `;` et `"`), sérialisation puis relecture identique |
| 5. Perte de connexion | arrêt brutal du serveur : `ConnectionLostException` sans blocage, reconnexion refusée proprement, puis reconnexion + ré-authentification après redémarrage |

L'interface Swing a aussi été lancée sous un écran virtuel (connexion réelle, 3 onglets affichés) : voir `docs/`.
Les scénarios graphiques de la liste du sujet peuvent se refaire à la main : lancer 3 clients, réserver le même créneau depuis deux d'entre eux, arrêter le serveur (Ctrl+C) puis cliquer sur *Actualiser* dans un client.

## 9. Recompiler

```
build.bat        (Windows)
./build.sh       (Linux / macOS)
```
Génère `dist/ReservationServer.jar` et `dist/ReservationClient.jar` (JDK 17+ requis : `javac -version`).

### Utiliser le driver MySQL officiel à la place de MariaDB
Copier `mysql-connector-j-x.y.z.jar` dans `lib/`, l'ajouter au `Class-Path` des manifestes de `build.sh`/`build.bat`, et changer `db.url` :
`jdbc:mysql://localhost:3306/ReservationDB?useSSL=false&allowPublicKeyRetrieval=true`

## 10. Problèmes fréquents

| Symptôme | Solution |
|---|---|
| `Access denied for user 'root'` | Mauvais mot de passe : corriger `config/db.properties` |
| `Communications link failure` / `Could not connect` | MySQL n'est pas démarré, ou mauvais port dans `db.url` |
| `Unknown database 'ReservationDB'` | Créer la base (section 3) |
| Le client affiche « Impossible de joindre le serveur » | Lancer d'abord `run-server`, vérifier hôte/port, pare-feu |
| `Address already in use` | Le port 5000 est occupé (un serveur tourne déjà) : `--port 5001` |
| Accents mal affichés dans la console Windows | Sans conséquence : `logs.txt`, CSV et base sont en UTF-8 |

> Environnement de test : Java 21 + MariaDB 10.11. La compatibilité MySQL 8 repose sur le driver MariaDB (standard JDBC) et du SQL portable, mais n'a pas été testée directement ici.
