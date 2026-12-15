package fr.eletutour.station.sas.controller;

import fr.eletutour.station.sas.dto.Amarrage;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
import fr.eletutour.station.sas.service.RegistreAmarrage;
import fr.eletutour.station.sas.service.VaisseauAbsentException;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Status;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * Le poste de quarantaine du sas : on n'amarre que ce qui a passé le contrôle.
 */
@Controller("/sas/amarrages")
public class AmarrageController {

    private final RegistreAmarrage registre;

    public AmarrageController(RegistreAmarrage registre) {
        this.registre = registre;
    }

    @Post
    @Status(HttpStatus.CREATED)
    public Amarrage amarrer(@Body @Valid DemandeAmarrage demande) {
        return registre.amarrer(demande);
    }

    @Get
    public List<Amarrage> amarrages() {
        return registre.amarrages();
    }

    @Delete("/{immatriculation}")
    public HttpResponse<Void> depart(@Pattern(regexp = "[A-Z]{3}-\\d{4}", message = "doit suivre le format AAA-0000")
                                     String immatriculation) {
        if (!registre.liberer(immatriculation)) {
            throw new VaisseauAbsentException(immatriculation);
        }
        return HttpResponse.noContent();
    }
}
