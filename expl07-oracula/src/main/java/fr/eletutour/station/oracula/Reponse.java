package fr.eletutour.station.oracula;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
public record Reponse(String reponse) {
}
