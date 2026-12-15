package fr.eletutour.station.acces;

import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.time.Instant;

/**
 * Un jeton de rafraîchissement délivré à un membre d'équipage, rangé sous forme d'empreinte.
 */
@MappedEntity("jeton_rafraichissement")
public record JetonRafraichissement(@Id String empreinte, String identifiant, boolean revoque, Instant creeLe) {
}
