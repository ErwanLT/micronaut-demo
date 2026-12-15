package fr.eletutour.station.archives;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Une note écrite à la main par l'équipage.
 */
@Serdeable
public record NoteEquipage(@NotBlank @Size(max = 500) String message) {
}
