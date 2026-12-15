package fr.eletutour.station.communication;

import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Un relevé reçu d'une sonde voisine.
 */
@Serdeable
@Schema(description = "Relevé transmis par une sonde voisine.")
public record Releve(String indicatif, double temperatureK, double radiationMsv, Instant horodatage) {
}
