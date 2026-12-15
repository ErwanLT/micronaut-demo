package fr.eletutour.station.communication;

import io.micronaut.retry.annotation.Fallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Le repli du client : quand une sonde ne répond plus, la baie rend son dernier relevé connu.
 * <p>
 * {@link Fallback} : ce bean implémente la même interface que le client, et Micronaut l'appelle à sa place
 * quand l'appel échoue (tentatives épuisées, ou disjoncteur ouvert).
 */
@Fallback
public class DernierContactConnu implements SondesVoisinesClient {

    private static final Logger LOG = LoggerFactory.getLogger(DernierContactConnu.class);

    private final MemoireReleves memoire;

    public DernierContactConnu(MemoireReleves memoire) {
        this.memoire = memoire;
    }

    @Override
    public Optional<Releve> releve(String indicatif) {
        Optional<Releve> dernier = memoire.dernier(indicatif);
        LOG.warn("Sonde {} injoignable : {}", indicatif,
                dernier.map(r -> "dernier relevé connu du " + r.horodatage()).orElse("aucun relevé en mémoire"));
        return dernier;
    }
}
