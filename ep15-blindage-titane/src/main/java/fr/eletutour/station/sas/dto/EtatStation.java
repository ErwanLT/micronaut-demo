package fr.eletutour.station.sas.dto;

import fr.eletutour.station.noyau.tableaudebord.NiveauAlerte;
import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * DTO exposant l'état de la station par le sas d'amarrage.
 * <p>
 * {@link Serdeable} déclenche la génération à la compilation du code de sérialisation/désérialisation JSON
 * et d'une introspection ({@code $EtatStation$Introspection}) : à l'exécution, aucune réflexion.
 */
@Serdeable
@Schema(description = "État de la station au moment de la requête.")
public record EtatStation(String nom,
                          String secteur,
                          NiveauAlerte niveauAlerte,
                          boolean supportVieActif,
                          String sourcePrincipale,
                          int puissanceKw,
                          String sourceSecours,
                          List<String> sondesLancees) {
}
