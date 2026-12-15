package fr.eletutour.station.sas.dto;

import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Un vaisseau amarré à un quai de la station.
 */
@Serdeable
@Schema(description = "Vaisseau amarré à un quai de la station.")
public record Amarrage(int quai, String immatriculation, String nomVaisseau, int equipage, Instant arrivee) {
}
