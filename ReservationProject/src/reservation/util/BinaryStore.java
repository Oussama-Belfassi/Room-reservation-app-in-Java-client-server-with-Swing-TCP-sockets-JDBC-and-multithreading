package reservation.util;

import reservation.model.Reservation;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Sauvegarde / lecture de la liste des réservations par sérialisation Java (fichier binaire). */
public final class BinaryStore {
    private BinaryStore() { }

    public static void save(List<Reservation> reservations, Path file) throws IOException {
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            out.writeObject(new ArrayList<>(reservations));
        }
    }

    @SuppressWarnings("unchecked")
    public static List<Reservation> load(Path file) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            in.setObjectInputFilter(SerialFilter.get());
            return (List<Reservation>) in.readObject();
        }
    }
}
