package fr.eletutour.station.noyau.tableaudebord;

/**
 * Le badge de mission, affiché sur le tableau de bord.
 * <p>
 * Il n'existe qu'en environnement {@code mission} : c'est la condition {@code @Requires(env = "mission")}
 * portée sur {@link BadgeDeMissionFactory} qui le déclare. Sans cet environnement, aucun bean de ce type
 * n'est présent dans le contexte.
 */
public class BadgeDeMission {

    private final String nom;

    public BadgeDeMission(String nom) {
        this.nom = nom;
    }

    public String nom() {
        return nom;
    }
}
