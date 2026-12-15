package fr.eletutour.station.tempestas;

import io.micronaut.serde.annotation.Serdeable;

/**
 * Ce qui passe sur la radio.
 *
 * @param type {@code arrivee}, {@code message} ou {@code depart}
 */
@Serdeable
public record MessageRadio(String de, String texte, String type) {
}
