package fr.eletutour.station.sas.controller;

import fr.eletutour.station.badge.Roles;
import fr.eletutour.station.sas.dto.Amarrage;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
import fr.eletutour.station.sas.erreur.ProblemeAmarrage;
import fr.eletutour.station.sas.erreur.ProblemeValidation;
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
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * Le poste de quarantaine du sas : on n'amarre que ce qui a passé le contrôle.
 * <p>
 * Depuis l'ép. 9, chaque amarrage écrit dans les archives (JDBC, bloquant) : on quitte la boucle d'événements.
 */
@Secured(SecurityRule.IS_AUTHENTICATED)
@SecurityRequirement(name = "badge")
@Controller("/sas/amarrages")
@ExecuteOn(TaskExecutors.BLOCKING)
@Tag(name = "Quarantaine", description = "Amarrage des vaisseaux, après contrôle sanitaire")
public class AmarrageController {

    private final RegistreAmarrage registre;

    public AmarrageController(RegistreAmarrage registre) {
        this.registre = registre;
    }

    @Secured(Roles.OFFICIER_DE_QUAI)
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    @ApiResponse(responseCode = "403", description = "Badge valide, mais sans le rôle requis")
    @Post
    @Status(HttpStatus.CREATED)
    @Operation(summary = "Demander un quai",
            description = "Le vaisseau obtient le premier quai libre si sa demande passe la quarantaine.")
    @ApiResponse(responseCode = "201", description = "Vaisseau amarré",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Amarrage.class)))
    @ApiResponse(responseCode = "400", description = "Demande refusée par la quarantaine",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeValidation.class)))
    @ApiResponse(responseCode = "409", description = "Vaisseau déjà à quai, ou plus de quai libre",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeAmarrage.class)))
    public Amarrage amarrer(@Body @Valid DemandeAmarrage demande) {
        return registre.amarrer(demande);
    }

    @Get
    @Operation(summary = "Lister les vaisseaux à quai")
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    public List<Amarrage> amarrages() {
        return registre.amarrages();
    }

    @Secured(Roles.OFFICIER_DE_QUAI)
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    @ApiResponse(responseCode = "403", description = "Badge valide, mais sans le rôle requis")
    @Delete("/{immatriculation}")
    @Operation(summary = "Libérer un quai")
    @ApiResponse(responseCode = "204", description = "Quai libéré")
    @ApiResponse(responseCode = "400", description = "Immatriculation mal formée",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeValidation.class)))
    @ApiResponse(responseCode = "404", description = "Aucun vaisseau à quai sous cette immatriculation",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemeAmarrage.class)))
    public HttpResponse<Void> depart(@Pattern(regexp = "[A-Z]{3}-\\d{4}", message = "doit suivre le format AAA-0000")
                                     String immatriculation) {
        if (!registre.liberer(immatriculation)) {
            throw new VaisseauAbsentException(immatriculation);
        }
        return HttpResponse.noContent();
    }
}
