package fr.eletutour.station.sas.erreur;

import io.swagger.v3.oas.annotations.media.Schema;

import java.net.URI;
import java.util.List;

/**
 * Description, pour le manuel de bord, du corps d'une réponse 400 produite par micronaut-problem-json.
 * <p>
 * Ce record ne sert qu'à la documentation : la réponse réelle est écrite par le module, pas par notre code.
 */
@Schema(description = "Demande refusée par la quarantaine : une entrée par contrainte non respectée.")
public record ProblemeValidation(
        @Schema(example = "https://zalando.github.io/problem/constraint-violation") URI type,
        @Schema(example = "Constraint Violation") String title,
        @Schema(example = "400") int status,
        List<Violation> violations) {

    @Schema(description = "Une contrainte non respectée.")
    public record Violation(
            @Schema(example = "amarrer.demande.immatriculation") String field,
            @Schema(example = "doit suivre le format AAA-0000") String message) {
    }
}
