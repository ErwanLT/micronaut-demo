package fr.eletutour.station.badge;

import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Serdeable
@Schema(description = "Badge d'un membre d'équipage : son identifiant et ses rôles.")
public record Badge(String identifiant, List<String> roles) {
}
