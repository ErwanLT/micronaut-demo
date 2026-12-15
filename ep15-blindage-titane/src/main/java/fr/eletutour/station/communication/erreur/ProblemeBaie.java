package fr.eletutour.station.communication.erreur;

import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.net.URI;

/**
 * Le corps d'un refus de la baie, au format {@code application/problem+json} (RFC 9457), avec l'indicatif de la
 * sonde en membre d'extension.
 */
@Serdeable
@Schema(description = "Refus de la baie de communication (RFC 9457).")
public record ProblemeBaie(
        @Schema(example = "https://station-aot1.example/problemes/sonde-inconnue") URI type,
        @Schema(example = "Sonde inconnue") String title,
        @Schema(example = "404") int status,
        @Schema(example = "aucune sonde OMEGA en orbite") String detail,
        @Schema(example = "/baie/releves/OMEGA") URI instance,
        @Schema(example = "OMEGA") String indicatif) {
}
