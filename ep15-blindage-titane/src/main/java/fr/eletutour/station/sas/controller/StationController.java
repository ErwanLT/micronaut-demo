package fr.eletutour.station.sas.controller;

import fr.eletutour.station.sas.dto.EtatStation;
import fr.eletutour.station.sas.service.StationService;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Le sas d'amarrage : point d'entrée HTTP de la station.
 */
@Secured(SecurityRule.IS_ANONYMOUS)
@Controller("/station")
@Tag(name = "Station", description = "État général de la station")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @Get("/etat")
    @Operation(summary = "Lire l'état de la station", description = "Configuration, énergie, support de vie et sondes lancées.")
    public EtatStation etat() {
        return stationService.etat();
    }
}
