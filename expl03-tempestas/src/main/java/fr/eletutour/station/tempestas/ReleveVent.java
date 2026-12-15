package fr.eletutour.station.tempestas;

import io.micronaut.serde.annotation.Serdeable;

/** Ce que l'anémomètre envoie à la vigie. */
@Serdeable
public record ReleveVent(int ventKmh) {
}
