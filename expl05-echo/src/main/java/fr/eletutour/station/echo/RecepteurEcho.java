package fr.eletutour.station.echo;

import io.micronaut.configuration.kafka.annotation.ErrorStrategy;
import io.micronaut.configuration.kafka.annotation.ErrorStrategyValue;
import io.micronaut.configuration.kafka.annotation.KafkaListener;
import io.micronaut.configuration.kafka.annotation.OffsetReset;
import io.micronaut.configuration.kafka.annotation.Topic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Le récepteur d'Écho : il lit le topic {@code transmissions} et archive chaque transmission en base.
 * <p>
 * Une transmission qui échoue est relue deux fois, à 200 ms d'intervalle. Après le troisième échec, Micronaut Kafka
 * la publie dans {@code transmissions.quarantaine} et passe à la suivante : un message illisible ne bloque pas la
 * partition.
 */
@KafkaListener(groupId = "echo", offsetReset = OffsetReset.EARLIEST, errorStrategy = @ErrorStrategy(
        value = ErrorStrategyValue.RETRY_TOPIC_ON_ERROR,
        retryTopicSuffixes = {".reprise-1", ".reprise-2"}, retryTopicDelays = {"200ms", "500ms"},
        dlq = "transmissions.quarantaine"))
public class RecepteurEcho {

    private static final Logger LOG = LoggerFactory.getLogger(RecepteurEcho.class);

    private final TransmissionsRecues archives;
    private final Clock horloge;
    private final Map<UUID, Integer> essais = new ConcurrentHashMap<>();

    RecepteurEcho(TransmissionsRecues archives, Clock horloge) {
        this.archives = archives;
        this.horloge = horloge;
    }

    @Topic("transmissions")
    void recevoir(Transmission transmission) {
        int essai = essais.merge(transmission.id(), 1, Integer::sum);
        if (transmission.contenu().contains("###")) {
            LOG.warn("Essai {} : transmission {} brouillée", essai, transmission.id());
            throw new TransmissionBrouilleeException(transmission);
        }
        int nouvelles = archives.archiver(transmission.id(), transmission.emetteur(), transmission.contenu(),
                transmission.emiseLe(), Instant.now(horloge));
        LOG.info("Transmission {} de {} {}", transmission.id(), transmission.emetteur(),
                nouvelles == 1 ? "archivée" : "déjà archivée, ignorée");
    }

    /** Combien de fois une transmission a été lue. */
    int essais(UUID id) {
        return essais.getOrDefault(id, 0);
    }
}
