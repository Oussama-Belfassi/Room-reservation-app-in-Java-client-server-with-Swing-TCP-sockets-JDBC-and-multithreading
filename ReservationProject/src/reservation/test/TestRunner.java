package reservation.test;

import reservation.client.ConnectionLostException;
import reservation.client.ReservationClient;
import reservation.client.ServerException;
import reservation.db.BusinessException;
import reservation.db.ReservationDAO;
import reservation.model.Reservation;
import reservation.model.Salle;
import reservation.model.Stats;
import reservation.server.ActivityLogger;
import reservation.server.ReservationServer;
import reservation.util.BinaryStore;
import reservation.util.CsvExporter;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests automatiques (section 6 du sujet). Démarre un serveur de test sur le port 5055 ;
 * seule la base ReservationDB (créée par sql/reservationdb.sql) doit être disponible.
 * Résultat écrit dans tests/test-results.txt. Code de sortie 0 si tout est OK.
 */
public class TestRunner {
    private static final int PORT = 5055;
    private static final String HOST = "localhost";
    private static final LocalDate DAY = LocalDate.now().plusDays(400);

    private static int passed, failed;
    private static final List<String> report = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path outDir = Path.of("tests");
        Files.createDirectories(outDir);
        ActivityLogger.setFile(outDir.resolve("logs-test.txt"));
        Files.deleteIfExists(outDir.resolve("logs-test.txt"));

        ReservationServer server = new ReservationServer(PORT);
        server.start();
        try {
            section("1. Authentification");
            testAuth();
            section("2. Opérations CRUD (réservations et salles)");
            testCrud();
            section("3. Trois clients connectés simultanément");
            testThreeClients();
            section("4. Réservations concurrentes (même salle, même créneau)");
            testConcurrentBooking();
            section("5. Fichiers : logs.txt, export CSV, sérialisation binaire");
            testFiles(outDir);
            section("6. Perte de connexion avec le serveur");
            testConnectionLoss(server);
        } finally {
            server.stop();
            cleanup();
        }
        report.add("");
        report.add("RESULTAT : " + passed + " test(s) réussi(s), " + failed + " échec(s)");
        System.out.println();
        report.forEach(System.out::println);
        try (PrintWriter w = new PrintWriter(outDir.resolve("test-results.txt").toFile(), "UTF-8")) {
            report.forEach(w::println);
        }
        System.exit(failed == 0 ? 0 : 1);
    }

    // ================================================================ tests

    private static void testAuth() throws Exception {
        try (ReservationClient c = new ReservationClient(HOST, PORT)) {
            c.connect();
            check("Mauvais mot de passe refusé", expectServerError(() -> c.login("admin@ecole.ma", "faux")));
            check("Email inconnu refusé", expectServerError(() -> c.login("inconnu@x.ma", "admin123")));
            check("Requête sans authentification refusée", expectServerError(c::listSalles));
            check("Connexion admin acceptée", "ADMIN".equals(c.login("admin@ecole.ma", "admin123").getRole()));
            check("Liste des salles après authentification", c.listSalles().size() >= 5);
        }
        try (ReservationClient c = connect("ahmed@ecole.ma", "user123")) {
            check("Connexion utilisateur simple acceptée", "USER".equals(c.getUser().getRole()));
            check("USER ne peut pas ajouter de salle", expectServerError(() -> c.addSalle(salle("Interdite", 10))));
        }
    }

    private static void testCrud() throws Exception {
        try (ReservationClient admin = connect("admin@ecole.ma", "admin123");
             ReservationClient ahmed = connect("ahmed@ecole.ma", "user123");
             ReservationClient salma = connect("salma@ecole.ma", "user123")) {

            Salle a101 = findSalle(admin, "Salle A101");
            // CREATE
            String msg = ahmed.addReservation(res(a101.getId(), DAY, 8, 10, "TEST-crud"));
            check("Ajout d'une réservation (« " + msg + " »)", msg.contains("confirmée"));
            Reservation r = findTest(ahmed, "TEST-crud");
            check("La réservation apparaît dans la liste", r != null && r.getIdUtilisateur() == ahmed.getUser().getId());
            // validation
            check("Heure de début >= fin refusée",
                    expectServerError(() -> ahmed.addReservation(res(a101.getId(), DAY, 12, 11, "TEST-invalide"))));
            check("Date passée refusée",
                    expectServerError(() -> ahmed.addReservation(res(a101.getId(), LocalDate.now().minusDays(1), 8, 10, "TEST-passe"))));
            Salle b202 = findSalle(admin, "Salle B202");
            check("Salle indisponible (hors service) refusée",
                    expectServerError(() -> ahmed.addReservation(res(b202.getId(), DAY, 8, 10, "TEST-hors-service"))));
            // UPDATE
            r.setHeureDebut(LocalTime.of(9, 0));
            r.setHeureFin(LocalTime.of(11, 0));
            r.setMotif("TEST-crud modifiée");
            ahmed.updateReservation(r);
            Reservation r2 = findTest(ahmed, "TEST-crud modifiée");
            check("Modification enregistrée (09:00-11:00)", r2 != null && r2.getHeureDebut().equals(LocalTime.of(9, 0)));
            // recherche
            check("Recherche par mot-clé", ahmed.searchReservations("TEST-crud").size() == 1);
            check("Recherche sans résultat", ahmed.searchReservations("zzz-aucun-resultat").isEmpty());
            // droits
            check("Un autre utilisateur ne peut pas modifier la réservation", expectServerError(() -> salma.updateReservation(r2)));
            check("Un autre utilisateur ne peut pas l'annuler", expectServerError(() -> salma.cancelReservation(r2.getId())));
            check("Un autre utilisateur ne peut pas la supprimer", expectServerError(() -> salma.deleteReservation(r2.getId())));
            // CANCEL : le créneau est libéré
            ahmed.cancelReservation(r2.getId());
            check("Annulation : statut ANNULEE", Reservation.ANNULEE.equals(findTest(ahmed, "TEST-crud modifiée").getStatut()));
            salma.addReservation(res(a101.getId(), DAY, 9, 11, "TEST-creneau-libere"));
            check("Le créneau annulé est de nouveau réservable", findTest(salma, "TEST-creneau-libere") != null);
            // DELETE par l'admin
            admin.deleteReservation(findTest(admin, "TEST-creneau-libere").getId());
            admin.deleteReservation(r2.getId());
            check("Suppression (admin) : plus aucune réservation TEST", findTest(admin, "TEST-") == null);

            // Salles (admin)
            admin.addSalle(salle("TEST-Salle", 25));
            Salle s = findSalle(admin, "TEST-Salle");
            check("Admin : ajout d'une salle", s != null && s.getCapacite() == 25);
            check("Nom de salle en double refusé", expectServerError(() -> admin.addSalle(salle("TEST-Salle", 10))));
            s.setCapacite(40);
            s.setDisponible(false);
            admin.updateSalle(s);
            Salle s2 = findSalle(admin, "TEST-Salle");
            check("Admin : modification d'une salle", s2.getCapacite() == 40 && !s2.isDisponible());
            admin.deleteSalle(s2.getId());
            check("Admin : suppression d'une salle", findSalle(admin, "TEST-Salle") == null);
            check("Salle avec réservations non supprimable", expectServerError(() -> admin.deleteSalle(a101.getId())));

            Stats st = admin.stats();
            check("Statistiques cohérentes (" + st.totalReservations + " réservations, " + st.totalSalles + " salles)",
                    st.totalReservations == st.confirmees + st.annulees && st.totalSalles >= 5
                            && st.parSalle.size() == st.totalSalles);
        }
    }

    private static void testThreeClients() throws Exception {
        String[][] accounts = {{"ahmed@ecole.ma", "user123"}, {"salma@ecole.ma", "user123"}, {"youssef@ecole.ma", "user123"}};
        List<Salle> salles;
        try (ReservationClient c = connect("admin@ecole.ma", "admin123")) { salles = c.listSalles(); }
        CountDownLatch allConnected = new CountDownLatch(3);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            final int n = i;
            futures.add(pool.submit(() -> {
                try (ReservationClient c = connect(accounts[n][0], accounts[n][1])) {
                    allConnected.countDown();
                    allConnected.await(); // les 3 sont connectés EN MÊME TEMPS avant de continuer
                    // chacun réserve une salle différente, au même horaire : aucun conflit
                    c.addReservation(res(salles.get(n).getId(), DAY.plusDays(1), 14, 16, "TEST-multi-" + n));
                    return c.getUser().getNom() + " a réservé " + salles.get(n).getNom();
                }
            }));
        }
        int ok = 0;
        for (Future<String> f : futures) {
            try { System.out.println("   " + f.get(20, TimeUnit.SECONDS)); ok++; }
            catch (Exception e) { System.out.println("   ERREUR : " + e); }
        }
        pool.shutdown();
        check("3 clients connectés simultanément ont tous été servis", ok == 3);
        try (ReservationClient c = connect("admin@ecole.ma", "admin123")) {
            check("Les 3 réservations sont en base", c.searchReservations("TEST-multi-").size() == 3);
        }
    }

    private static void testConcurrentBooking() throws Exception {
        final int N = 8;
        int salleId;
        try (ReservationClient c = connect("admin@ecole.ma", "admin123")) { salleId = findSalle(c, "Amphi 1").getId(); }

        // --- (a) via le serveur : 8 clients, même salle, même jour, horaires qui se chevauchent
        String[][] accounts = {{"ahmed@ecole.ma", "user123"}, {"salma@ecole.ma", "user123"}, {"youssef@ecole.ma", "user123"}};
        ExecutorService pool = Executors.newFixedThreadPool(N);
        CyclicBarrier barrier = new CyclicBarrier(N);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < N; i++) {
            final int n = i;
            futures.add(pool.submit(() -> {
                try (ReservationClient c = connect(accounts[n % 3][0], accounts[n % 3][1])) {
                    barrier.await(); // départ simultané
                    // créneaux 10:00-12:00, 11:00-13:00, ... tous chevauchants
                    return c.addReservation(res(salleId, DAY.plusDays(2), 10, 12, "TEST-course-" + n));
                } catch (ServerException e) {
                    return "REFUSE: " + e.getMessage();
                }
            }));
        }
        int success = 0, refused = 0;
        String sampleRefusal = "";
        for (Future<String> f : futures) {
            String s = f.get(30, TimeUnit.SECONDS);
            if (s.startsWith("REFUSE")) {
                refused++;
                sampleRefusal = s;
                if (!s.contains("indisponible")) refused += 1000; // message inattendu
            } else success++;
        }
        pool.shutdown();
        System.out.println("   Exemple de message reçu par les perdants : " + sampleRefusal);
        check("Serveur : exactement 1 client sur " + N + " obtient la réservation", success == 1);
        check("Serveur : les " + (N - 1) + " autres reçoivent « salle indisponible »", refused == N - 1);
        try (ReservationClient c = connect("admin@ecole.ma", "admin123")) {
            long confirmed = c.searchReservations("TEST-course-").stream()
                    .filter(r -> Reservation.CONFIRMEE.equals(r.getStatut())).count();
            check("Base : une seule réservation confirmée pour le créneau", confirmed == 1);
        }

        // --- (b) directement sur la base, SANS le verrou du serveur : la base seule doit suffire
        ReservationDAO dao = new ReservationDAO();
        ExecutorService pool2 = Executors.newFixedThreadPool(N);
        CyclicBarrier barrier2 = new CyclicBarrier(N);
        AtomicInteger okDb = new AtomicInteger(), koDb = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < N; i++) {
            final int n = i;
            fs.add(pool2.submit(() -> {
                Reservation r = res(salleId, DAY.plusDays(3), 8 + (n % 2), 11, "TEST-db-" + n);
                r.setIdUtilisateur(2);
                try {
                    barrier2.await();
                    dao.insert(r);
                    okDb.incrementAndGet();
                } catch (BusinessException e) {
                    koDb.incrementAndGet();
                } catch (Exception e) {
                    System.out.println("   Erreur inattendue : " + e);
                }
                return null;
            }));
        }
        for (Future<?> f : fs) f.get(30, TimeUnit.SECONDS);
        pool2.shutdown();
        check("Base seule (sans verrou serveur) : 1 succès, " + (N - 1) + " refus (obtenu "
                + okDb + "/" + koDb + ")", okDb.get() == 1 && koDb.get() == N - 1);
    }

    private static void testFiles(Path dir) throws Exception {
        List<Reservation> all;
        try (ReservationClient c = connect("admin@ecole.ma", "admin123")) {
            all = c.listReservations();
            c.logEvent("EXPORT_CSV test");
        }
        Path csv = dir.resolve("export-test.csv");
        CsvExporter.export(all, csv);
        List<String> lines = Files.readAllLines(csv);
        check("CSV : en-tête + 1 ligne par réservation (" + all.size() + ")", lines.size() == all.size() + 1);
        check("CSV : colonnes attendues", lines.get(0).contains("ID;Salle;Utilisateur;Date;Heure début;Heure fin;Motif;Statut"));

        Reservation special = res(1, DAY, 8, 9, "Motif; avec \"guillemets\" et point-virgule");
        special.setNomSalle("S");
        special.setNomUtilisateur("U");
        CsvExporter.export(List.of(special), csv);
        check("CSV : échappement des « ; » et des guillemets",
                Files.readAllLines(csv).get(1).contains("\"Motif; avec \"\"guillemets\"\" et point-virgule\""));

        Path bin = dir.resolve("export-test.dat");
        BinaryStore.save(all, bin);
        List<Reservation> back = BinaryStore.load(bin);
        check("Binaire : relecture identique (" + back.size() + " réservations)",
                back.size() == all.size()
                        && Objects.equals(back.get(0).getMotif(), all.get(0).getMotif())
                        && back.get(0).getDate().equals(all.get(0).getDate()));

        String logs = Files.readString(dir.resolve("logs-test.txt"));
        check("logs.txt : date | utilisateur | opération | résultat",
                logs.lines().anyMatch(l -> l.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2} \\| admin@ecole.ma \\| LOGIN \\| SUCCES.*")));
        check("logs.txt : échecs enregistrés (ECHEC)", logs.contains("ECHEC"));
        check("logs.txt : évènement client EXPORT_CSV", logs.contains("EXPORT_CSV test") || logs.contains("LOG_EVENT"));
        Files.deleteIfExists(csv);
        Files.deleteIfExists(bin);
    }

    private static void testConnectionLoss(ReservationServer server) throws Exception {
        ReservationClient c = connect("ahmed@ecole.ma", "user123");
        check("Client connecté avant la panne", c.listSalles().size() >= 5);
        server.stop(); // coupe le serveur ET les connexions ouvertes
        Thread.sleep(300);
        boolean lost1 = false;
        try { c.listSalles(); } catch (ConnectionLostException e) { lost1 = true; }
        check("Perte de connexion détectée proprement (ConnectionLostException, pas de blocage)", lost1);
        boolean lost2 = false;
        try { c.reconnect(); } catch (ConnectionLostException e) { lost2 = true; }
        check("Reconnexion impossible tant que le serveur est arrêté (erreur propre)", lost2);
        ReservationServer second = new ReservationServer(PORT);
        second.start();
        try {
            c.reconnect();
            check("Après redémarrage : reconnexion + ré-authentification automatiques",
                    c.getUser() != null && c.listSalles().size() >= 5);
        } finally {
            c.close();
            second.stop();
        }
    }

    // ================================================================ utilitaires

    private static ReservationClient connect(String email, String pwd) throws Exception {
        ReservationClient c = new ReservationClient(HOST, PORT);
        c.connect();
        c.login(email, pwd);
        return c;
    }

    private static Reservation res(int salleId, LocalDate d, int h1, int h2, String motif) {
        Reservation r = new Reservation();
        r.setIdSalle(salleId);
        r.setDate(d);
        r.setHeureDebut(LocalTime.of(h1, 0));
        r.setHeureFin(LocalTime.of(h2, 0));
        r.setMotif(motif);
        return r;
    }

    private static Salle salle(String nom, int cap) { return new Salle(0, nom, "Cours", cap, true); }

    private static Salle findSalle(ReservationClient c, String nom) throws Exception {
        return c.listSalles().stream().filter(s -> s.getNom().equals(nom)).findFirst().orElse(null);
    }

    private static Reservation findTest(ReservationClient c, String motif) throws Exception {
        return c.listReservations().stream()
                .filter(r -> r.getMotif() != null && r.getMotif().startsWith(motif)).findFirst().orElse(null);
    }

    private interface Thrower { void run() throws Exception; }

    private static boolean expectServerError(Thrower t) {
        try { t.run(); return false; }
        catch (ServerException e) { return true; }
        catch (Exception e) { return false; }
    }

    private static void section(String title) {
        System.out.println("\n== " + title);
        report.add("");
        report.add("== " + title);
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        String line = (ok ? "[ OK ] " : "[ECHEC] ") + name;
        System.out.println(line);
        report.add(line);
    }

    /** Supprime toutes les données créées par les tests (motifs TEST-...). */
    private static void cleanup() {
        try (java.sql.Connection c = reservation.db.DatabaseConnection.getConnection();
             java.sql.Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM Reservation WHERE motif LIKE 'TEST-%'");
            st.executeUpdate("DELETE FROM Salle WHERE nom LIKE 'TEST-%'");
        } catch (Exception e) {
            System.out.println("Nettoyage impossible : " + e);
        }
    }
}
