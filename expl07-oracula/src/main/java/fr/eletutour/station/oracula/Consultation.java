package fr.eletutour.station.oracula;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Serdeable
public record Consultation(@NotBlank @Size(max = 500) String question) {
}
