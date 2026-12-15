package fr.eletutour.station.sas.erreur;

import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.net.URI;

/**
 * Le corps d'un refus du sas, au format {@code application/problem+json} (RFC 9457).
 * <p>
 * Les cinq premiers champs sont ceux de la RFC. {@code immatriculation} est un membre d'extension : la RFC le place
 * au même niveau que les autres, ce que fait naturellement un record sérialisé par Serde.
 */
@Serdeable
@Schema(description = "Demande valide, refusée par le registre des quais.")
public record ProblemeAmarrage(
        @Schema(example = "https://station-aot1.example/problemes/amarrage-refuse") URI type,
        @Schema(example = "Amarrage refusé") String title,
        @Schema(example = "409") int status,
        @Schema(example = "aucun quai libre sur les 2 de la station") String detail,
        @Schema(example = "/sas/amarrages") URI instance,
        @Schema(description = "Membre d'extension : le vaisseau refusé.", example = "LYR-3310") String immatriculation) {
}
