package fr.eletutour.station.badge;

import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.client.HttpClient;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les badges de test : deux membres d'équipage créés par la migration {@code V2__equipage.sql}.
 * Ce sont des valeurs de démonstration, pas des secrets.
 * <p>
 * Depuis l'ép. 12, on ne présente plus le mot de passe à chaque requête : on l'échange une fois contre un jeton
 * sur {@code /login}, et on présente le jeton. Les jetons sont gardés pour toute la suite de tests : ils sont
 * signés avec le secret de test, qui ne change pas d'un contexte à l'autre.
 */
public final class Badges {

    /** Officière de quai : peut amarrer et faire partir les vaisseaux. */
    public static final String VEGA = "vega";
    public static final String VEGA_MOT_DE_PASSE = "orbite-basse-1";

    /** Membre d'équipage : consulte, écrit dans le journal, mais n'ouvre pas le sas. */
    public static final String LYRA = "lyra";
    public static final String LYRA_MOT_DE_PASSE = "anneaux-de-saturne";

    private static final Map<String, String> JETONS = new ConcurrentHashMap<>();

    private Badges() {
    }

    /** Se connecte sur /login et renvoie toute la réponse (jeton d'accès, jeton de rafraîchissement…). */
    public static Map<String, Object> connexion(HttpClient client, String identifiant, String motDePasse) {
        return client.toBlocking().retrieve(
                HttpRequest.POST("/login", Map.of("username", identifiant, "password", motDePasse)),
                Argument.mapOf(String.class, Object.class));
    }

    public static String jeton(HttpClient client, String identifiant, String motDePasse) {
        return JETONS.computeIfAbsent(identifiant,
                id -> (String) connexion(client, id, motDePasse).get("access_token"));
    }

    public static <T> MutableHttpRequest<T> vega(HttpClient client, MutableHttpRequest<T> requete) {
        return requete.bearerAuth(jeton(client, VEGA, VEGA_MOT_DE_PASSE));
    }

    public static <T> MutableHttpRequest<T> lyra(HttpClient client, MutableHttpRequest<T> requete) {
        return requete.bearerAuth(jeton(client, LYRA, LYRA_MOT_DE_PASSE));
    }
}
