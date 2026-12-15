package fr.eletutour.station.voisinage;

import io.micronaut.context.annotation.Property;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.http.annotation.Status;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.rules.SecurityRule;
import io.swagger.v3.oas.annotations.Hidden;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Simulateur de sondes voisines. Une vraie sonde vivrait ailleurs ; ici, la station joue les deux rôles pour que
 * l'épisode tourne sans autre service. La baie de communication l'appelle par HTTP, comme une sonde distante.
 */
@Hidden
@Secured(SecurityRule.IS_ANONYMOUS)
@Controller("/voisinage/sondes")
public class SondeVoisineController {

    private final Clock horloge;
    private final List<String> sondesEnOrbite;
    private final PluieDeMeteorites meteorites;

    public SondeVoisineController(Clock horloge,
                                  @Property(name = "voisinage.sondes-en-orbite") List<String> sondesEnOrbite,
                                  PluieDeMeteorites meteorites) {
        this.horloge = horloge;
        this.sondesEnOrbite = sondesEnOrbite;
        this.meteorites = meteorites;
    }

    /** Un Optional vide devient un 404 : la sonde n'existe pas. */
    @Get("/{indicatif}/releve")
    public Optional<ReleveEmis> releve(String indicatif) {
        if (!sondesEnOrbite.contains(indicatif)) {
            return Optional.empty();
        }
        if (meteorites.touche(indicatif)) {
            throw new HttpStatusException(HttpStatus.SERVICE_UNAVAILABLE, "sonde " + indicatif + " touchée par une météorite");
        }
        ThreadLocalRandom aleatoire = ThreadLocalRandom.current();
        return Optional.of(new ReleveEmis(indicatif,
                Math.round(aleatoire.nextDouble(2.7, 400.0) * 10) / 10.0,
                Math.round(aleatoire.nextDouble(0.0, 5.0) * 100) / 100.0,
                Instant.now(horloge)));
    }

    /** Déclenche une pluie de météorites : chaque sonde échoue à ses n prochains appels. */
    @Post("/meteorites")
    @Status(HttpStatus.NO_CONTENT)
    public void declencher(@QueryValue int pannes) {
        meteorites.declencher(pannes);
    }

    /** Fin de la pluie : les sondes répondent de nouveau. */
    @Delete("/meteorites")
    @Status(HttpStatus.NO_CONTENT)
    public void calmer() {
        meteorites.calmer();
    }
}
