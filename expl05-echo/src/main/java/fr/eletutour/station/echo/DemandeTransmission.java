package fr.eletutour.station.echo;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Serdeable
public record DemandeTransmission(@NotBlank @Size(max = 50) String emetteur, @NotBlank @Size(max = 500) String contenu) {
}
