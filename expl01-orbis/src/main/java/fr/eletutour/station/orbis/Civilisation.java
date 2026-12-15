package fr.eletutour.station.orbis;

import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

/** Une civilisation disparue, dont Orbis conserve les archives. */
@MappedEntity("civilisation")
public record Civilisation(@Id @GeneratedValue Long id, String nom, String galaxie) {
}
