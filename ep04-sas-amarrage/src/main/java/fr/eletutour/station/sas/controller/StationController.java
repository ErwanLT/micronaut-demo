package fr.eletutour.station.sas.controller;

import fr.eletutour.station.sas.dto.EtatStation;
import fr.eletutour.station.sas.service.StationService;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;

/**
 * Le sas d'amarrage : point d'entrée HTTP de la station.
 */
@Controller("/station")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @Get("/etat")
    public EtatStation etat() {
        return stationService.etat();
    }
}
