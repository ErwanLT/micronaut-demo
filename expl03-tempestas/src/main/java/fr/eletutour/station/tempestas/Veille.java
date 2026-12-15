package fr.eletutour.station.tempestas;

import io.micronaut.serde.annotation.Serdeable;

/** Le premier événement de chaque connexion : le dernier bulletin émis au moment où le client arrive. */
@Serdeable
public record Veille(long dernierBulletin) {
}
