package fr.eletutour.station.communication;

import jakarta.inject.Singleton;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Le dernier relevé reçu de chaque sonde. Le repli s'en sert quand la sonde ne répond plus.
 */
@Singleton
public class MemoireReleves {

    private final Map<String, Releve> derniers = new ConcurrentHashMap<>();

    public void retenir(Releve releve) {
        derniers.put(releve.indicatif(), releve);
    }

    public Optional<Releve> dernier(String indicatif) {
        return Optional.ofNullable(derniers.get(indicatif));
    }
}
