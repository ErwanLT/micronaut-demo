package fr.eletutour.station.voisinage;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/**
 * Ce qu'une sonde voisine émet. La station a sa propre classe pour le recevoir : seul le JSON est partagé.
 */
@Serdeable
public record ReleveEmis(String indicatif, double temperatureK, double radiationMsv, Instant horodatage) {
}
