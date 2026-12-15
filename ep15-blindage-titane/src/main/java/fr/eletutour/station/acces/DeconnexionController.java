package fr.eletutour.station.acces;

import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Status;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rendre son badge : révoque tous les jetons de rafraîchissement du membre.
 */
@Controller("/equipage")
@Secured(SecurityRule.IS_AUTHENTICATED)
@SecurityRequirement(name = "badge")
@Tag(name = "Équipage")
public class DeconnexionController {

    private final RegistreJetons jetons;

    public DeconnexionController(RegistreJetons jetons) {
        this.jetons = jetons;
    }

    @Post("/deconnexion")
    @Status(HttpStatus.NO_CONTENT)
    @ExecuteOn(TaskExecutors.BLOCKING)
    @Operation(summary = "Rendre son badge",
            description = "Révoque les jetons de rafraîchissement. Le jeton d'accès reste valide jusqu'à son expiration.")
    @ApiResponse(responseCode = "204", description = "Jetons de rafraîchissement révoqués")
    @ApiResponse(responseCode = "401", description = "Jeton absent ou refusé")
    public void deconnexion(Authentication authentication) {
        jetons.revoquerTout(authentication.getName());
    }
}
