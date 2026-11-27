package reservation.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Journal des opérations : logs.txt (date | utilisateur | opération | résultat). */
public final class ActivityLogger {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static volatile Path file = Path.of("logs.txt");

    private ActivityLogger() { }

    public static void setFile(Path f) { file = f; }

    /** Thread-safe : plusieurs ClientHandler écrivent en même temps. */
    public static synchronized void log(String user, String operation, String result) {
        String line = LocalDateTime.now().format(FMT) + " | " + (user == null ? "-" : user)
                + " | " + operation + " | " + result.replace('\n', ' ');
        try {
            Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Écriture dans logs.txt impossible : " + e.getMessage());
        }
        System.out.println(line);
    }
}
