package fr.eletutour.station.sas.dto;

import fr.eletutour.station.sas.quarantaine.DesinfectionRecente;
import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Ce qu'un vaisseau présente au sas pour demander à s'amarrer.
 * <p>
 * Le processeur de micronaut-validation recopie ces contraintes dans l'introspection générée ; à l'exécution,
 * le validateur les lit sans réflexion.
 */
@Serdeable
@Schema(description = "Demande d'amarrage présentée au sas par un vaisseau.")
public record DemandeAmarrage(
        @NotBlank
        @Pattern(regexp = "[A-Z]{3}-\\d{4}", message = "doit suivre le format AAA-0000")
        String immatriculation,

        @NotBlank
        @Size(max = 40)
        String nomVaisseau,

        @Min(1)
        @Max(12)
        int equipage,

        @NotNull
        @DesinfectionRecente
        LocalDate derniereDesinfection) {
}
