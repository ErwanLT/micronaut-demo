package fr.eletutour.station.voisinage;

import io.micronaut.context.annotation.Property;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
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
@Controller("/voisinage/sondes")
public class SondeVoisineController {

    private final Clock horloge;
    private final List<String> sondesEnOrbite;

    public SondeVoisineController(Clock horloge,
                                  @Property(name = "voisinage.sondes-en-orbite") List<String> sondesEnOrbite) {
        this.horloge = horloge;
        this.sondesEnOrbite = sondesEnOrbite;
    }

    /** Un Optional vide devient un 404 : la sonde n'existe pas. */
    @Get("/{indicatif}/releve")
    public Optional<ReleveEmis> releve(String indicatif) {
        if (!sondesEnOrbite.contains(indicatif)) {
            return Optional.empty();
        }
        ThreadLocalRandom aleatoire = ThreadLocalRandom.current();
        return Optional.of(new ReleveEmis(indicatif,
                Math.round(aleatoire.nextDouble(2.7, 400.0) * 10) / 10.0,
                Math.round(aleatoire.nextDouble(0.0, 5.0) * 100) / 100.0,
                Instant.now(horloge)));
    }
}
