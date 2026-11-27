package reservation.model;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Statistiques affichées dans le tableau de bord. */
public class Stats implements Serializable {
    private static final long serialVersionUID = 1L;

    public int totalReservations;
    public int confirmees;
    public int annulees;
    public int aujourdhui;
    public int totalSalles;
    public int sallesDisponibles;
    /** nom de salle -> nombre de réservations confirmées */
    public LinkedHashMap<String, Integer> parSalle = new LinkedHashMap<>();
}
