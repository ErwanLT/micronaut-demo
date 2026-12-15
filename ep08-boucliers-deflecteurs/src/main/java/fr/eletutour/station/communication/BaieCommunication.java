package fr.eletutour.station.communication;

import io.micronaut.context.annotation.Property;
import io.micronaut.retry.CircuitState;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;

/**
 * La baie de communication : interroge les sondes voisines que la station suit.
 */
@Singleton
public class BaieCommunication {

    private final SondesVoisinesClient sondes;
    private final List<String> sondesSuivies;
    private final MemoireReleves memoire;
    private final TableauBouclier bouclier;

    public BaieCommunication(SondesVoisinesClient sondes,
                             @Property(name = "station.baie.sondes-suivies") List<String> sondesSuivies,
                             MemoireReleves memoire,
                             TableauBouclier bouclier) {
        this.sondes = sondes;
        this.sondesSuivies = sondesSuivies;
        this.memoire = memoire;
        this.bouclier = bouclier;
    }

    /** Le relevé d'une sonde ; chaque relevé reçu est retenu pour le repli. */
    public Optional<Releve> releve(String indicatif) {
        Optional<Releve> releve = sondes.releve(indicatif);
        releve.ifPresent(memoire::retenir);
        return releve;
    }

    public CircuitState etatBouclier() {
        return bouclier.etat();
    }

    /** Un relevé par sonde suivie, dans l'ordre de la configuration. Une sonde muette est ignorée. */
    public List<Releve> releves() {
        return sondesSuivies.stream()
                .map(this::releve)
                .flatMap(Optional::stream)
                .toList();
    }
}
