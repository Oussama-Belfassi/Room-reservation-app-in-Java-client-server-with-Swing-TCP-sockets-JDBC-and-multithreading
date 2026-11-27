package reservation.util;

import reservation.model.Reservation;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Exportation des réservations au format CSV (séparateur « ; », lisible par Excel). */
public final class CsvExporter {
    private CsvExporter() { }

    public static void export(List<Reservation> reservations, Path file) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write('﻿'); // BOM UTF-8 pour qu'Excel affiche correctement les accents
            w.write("ID;Salle;Utilisateur;Date;Heure début;Heure fin;Motif;Statut");
            w.newLine();
            for (Reservation r : reservations) {
                w.write(String.join(";",
                        String.valueOf(r.getId()),
                        esc(r.getNomSalle()),
                        esc(r.getNomUtilisateur()),
                        String.valueOf(r.getDate()),
                        String.valueOf(r.getHeureDebut()),
                        String.valueOf(r.getHeureFin()),
                        esc(r.getMotif()),
                        esc(r.getStatut())));
                w.newLine();
            }
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
