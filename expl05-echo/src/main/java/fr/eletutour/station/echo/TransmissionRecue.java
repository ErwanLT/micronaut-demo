package fr.eletutour.station.echo;

import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;
import java.util.UUID;

@MappedEntity("transmission_recue")
@Serdeable
public record TransmissionRecue(@Id UUID id, String emetteur, String contenu, Instant emiseLe, Instant recueLe) {
}
