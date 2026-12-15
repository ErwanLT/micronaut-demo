package fr.eletutour.station.sas.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/**
 * Un vaisseau amarré à un quai de la station.
 */
@Serdeable
public record Amarrage(int quai, String immatriculation, String nomVaisseau, int equipage, Instant arrivee) {
}
