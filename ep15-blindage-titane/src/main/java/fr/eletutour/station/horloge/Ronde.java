package fr.eletutour.station.horloge;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/**
 * Le compte rendu d'une ronde des sondes.
 *
 * @param numero          numéro de la ronde depuis le démarrage
 * @param debut           heure de début, selon l'horloge de bord
 * @param dureeMs         durée de la ronde
 * @param sondesAuRapport nombre de sondes qui ont répondu
 * @param fil             le thread qui a fait la ronde
 */
@Serdeable
public record Ronde(int numero, Instant debut, long dureeMs, int sondesAuRapport, String fil) {
}
