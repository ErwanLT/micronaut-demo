package fr.eletutour.station.echo;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;
import java.util.UUID;

/** Un message confié au relais. Sérialisé en JSON par Micronaut Serde dans le topic {@code transmissions}. */
@Serdeable
public record Transmission(UUID id, String emetteur, String contenu, Instant emiseLe) {
}
