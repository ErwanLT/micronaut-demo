package fr.eletutour.station.communication;

import io.micronaut.context.annotation.Property;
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

    public BaieCommunication(SondesVoisinesClient sondes,
                             @Property(name = "station.baie.sondes-suivies") List<String> sondesSuivies) {
        this.sondes = sondes;
        this.sondesSuivies = sondesSuivies;
    }

    public Optional<Releve> releve(String indicatif) {
        return sondes.releve(indicatif);
    }

    /** Un relevé par sonde suivie, dans l'ordre de la configuration. Une sonde muette est ignorée. */
    public List<Releve> releves() {
        return sondesSuivies.stream()
                .map(sondes::releve)
                .flatMap(Optional::stream)
                .toList();
    }
}
