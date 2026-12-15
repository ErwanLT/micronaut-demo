package fr.eletutour.station.badge;

import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Le lecteur de badge : dit qui vient de se présenter, et avec quels rôles.
 */
@Controller("/equipage")
@Secured(SecurityRule.IS_AUTHENTICATED)
@SecurityRequirement(name = "badge")
@Tag(name = "Équipage", description = "Les badges de l'équipage")
public class BadgeController {

    @Get("/badge")
    @Operation(summary = "Lire son propre badge")
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    public Badge badge(Authentication authentication) {
        return new Badge(authentication.getName(), authentication.getRoles().stream().sorted().toList());
    }
}
