package fr.eletutour.station.badge;

import io.micronaut.http.MutableHttpRequest;

/**
 * Les badges de test : deux membres d'équipage créés par la migration {@code V2__equipage.sql}.
 * Ce sont des valeurs de démonstration, pas des secrets.
 */
public final class Badges {

    /** Officière de quai : peut amarrer et faire partir les vaisseaux. */
    public static final String VEGA = "vega";
    public static final String VEGA_MOT_DE_PASSE = "orbite-basse-1";

    /** Membre d'équipage : consulte, écrit dans le journal, mais n'ouvre pas le sas. */
    public static final String LYRA = "lyra";
    public static final String LYRA_MOT_DE_PASSE = "anneaux-de-saturne";

    private Badges() {
    }

    public static <T> MutableHttpRequest<T> vega(MutableHttpRequest<T> requete) {
        return requete.basicAuth(VEGA, VEGA_MOT_DE_PASSE);
    }

    public static <T> MutableHttpRequest<T> lyra(MutableHttpRequest<T> requete) {
        return requete.basicAuth(LYRA, LYRA_MOT_DE_PASSE);
    }
}
