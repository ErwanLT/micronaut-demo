package fr.eletutour.station.horloge;

import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * L'horloge de mission, consultable par tous comme l'état de la station.
 */
@Controller("/station/horloge")
@Secured(SecurityRule.IS_ANONYMOUS)
@Tag(name = "Station")
public class HorlogeController {

    private final RondeDesSondes ronde;

    public HorlogeController(RondeDesSondes ronde) {
        this.ronde = ronde;
    }

    @Get
    @Operation(summary = "État de l'horloge de mission", description = "Nombre de rondes des sondes, et la dernière.")
    public EtatHorloge etat() {
        return ronde.etat();
    }
}
