package fr.eletutour.station.communication;

import fr.eletutour.station.communication.erreur.ProblemeBaie;
import fr.eletutour.station.communication.erreur.SondeInconnueException;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

/**
 * Le pupitre de la baie : relaie à l'extérieur les relevés des sondes voisines.
 * <p>
 * {@link ExecuteOn} : le client HTTP bloque en attendant la sonde, on ne le fait pas sur la boucle d'événements de
 * Netty, qui doit rester libre pour accepter les requêtes.
 */
@Controller("/baie/releves")
@ExecuteOn(TaskExecutors.BLOCKING)
@Tag(name = "Baie de communication", description = "Relevés des sondes voisines")
public class BaieCommunicationController {

    private final BaieCommunication baie;

    public BaieCommunicationController(BaieCommunication baie) {
        this.baie = baie;
    }

    @Get
    @Operation(summary = "Relevés de toutes les sondes suivies")
    public List<Releve> releves() {
        return baie.releves();
    }

    @Get("/{indicatif}")
    @Operation(summary = "Relevé d'une sonde voisine")
    @ApiResponse(responseCode = "200", description = "Relevé de la sonde",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Releve.class)))
    @ApiResponse(responseCode = "404", description = "Sonde inconnue",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeBaie.class)))
    public Releve releve(String indicatif) {
        // Un Optional vide donnerait un 404 du framework, sans un mot d'explication : on dit ce qui manque.
        return baie.releve(indicatif).orElseThrow(() -> new SondeInconnueException(indicatif));
    }
}
