package fr.eletutour.station.communication;

import fr.eletutour.station.communication.erreur.ProblemeBaie;
import fr.eletutour.station.communication.erreur.SondeInconnueException;
import fr.eletutour.station.communication.erreur.SondesInjoignablesException;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.retry.CircuitState;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;
import java.util.Map;

/**
 * Le pupitre de la baie : relaie à l'extérieur les relevés des sondes voisines.
 * <p>
 * {@link ExecuteOn} : le client HTTP bloque en attendant la sonde, on ne le fait pas sur la boucle d'événements de
 * Netty, qui doit rester libre pour accepter les requêtes.
 */
@Secured(SecurityRule.IS_ANONYMOUS)
@Controller("/baie")
@ExecuteOn(TaskExecutors.BLOCKING)
@Tag(name = "Baie de communication", description = "Relevés des sondes voisines")
public class BaieCommunicationController {

    private final BaieCommunication baie;

    public BaieCommunicationController(BaieCommunication baie) {
        this.baie = baie;
    }

    @Get("/releves")
    @Operation(summary = "Relevés de toutes les sondes suivies")
    public List<Releve> releves() {
        return baie.releves();
    }

    @Get("/releves/{indicatif}")
    @Operation(summary = "Relevé d'une sonde voisine")
    @ApiResponse(responseCode = "200", description = "Relevé de la sonde, éventuellement le dernier connu",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Releve.class)))
    @ApiResponse(responseCode = "404", description = "Sonde inconnue",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeBaie.class)))
    @ApiResponse(responseCode = "503", description = "Sondes injoignables et aucun relevé en mémoire",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeBaie.class)))
    public Releve releve(String indicatif) {
        return baie.releve(indicatif).orElseThrow(() -> baie.etatBouclier() == CircuitState.OPEN
                // Disjoncteur ouvert : le repli n'avait rien en mémoire. Ce n'est pas une sonde inconnue.
                ? new SondesInjoignablesException(indicatif)
                : new SondeInconnueException(indicatif));
    }

    @Get("/bouclier")
    @Operation(summary = "État du disjoncteur des sondes voisines", description = "CLOSED : appels normaux. OPEN : sondes coupées, repli actif.")
    public Map<String, CircuitState> bouclier() {
        return Map.of("disjoncteur", baie.etatBouclier());
    }
}
