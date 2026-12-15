package fr.eletutour.station.horloge;

import fr.eletutour.station.acces.RegistreJetons;
import fr.eletutour.station.archives.ArchivisteDeBord;
import fr.eletutour.station.archives.CategorieJournal;
import io.micronaut.context.annotation.Property;
import io.micronaut.scheduling.annotation.Scheduled;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Le ménage de nuit : retire les jetons de rafraîchissement révoqués ou expirés (ép. 12). Sans lui, la table ne
 * fait que grandir, une ligne par connexion.
 */
@Singleton
public class MenageDesJetons {

    private final RegistreJetons jetons;
    private final ArchivisteDeBord archiviste;
    private final Clock horloge;
    private final Duration dureeRafraichissement;

    public MenageDesJetons(RegistreJetons jetons, ArchivisteDeBord archiviste, Clock horloge,
                           @Property(name = "station.acces.duree-rafraichissement") Duration dureeRafraichissement) {
        this.jetons = jetons;
        this.archiviste = archiviste;
        this.horloge = horloge;
        this.dureeRafraichissement = dureeRafraichissement;
    }

    @Scheduled(cron = "${station.horloge.menage-jetons}", zoneId = "UTC")
    void menage() {
        int retires = jetons.purger(Instant.now(horloge).minus(dureeRafraichissement));
        if (retires > 0) {
            archiviste.consigner(CategorieJournal.MAINTENANCE,
                    retires + " jeton(s) de rafraîchissement révoqué(s) ou expiré(s) retiré(s)");
        }
    }
}
