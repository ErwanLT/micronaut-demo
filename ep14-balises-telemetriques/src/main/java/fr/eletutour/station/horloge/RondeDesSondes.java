package fr.eletutour.station.horloge;

import fr.eletutour.station.communication.BaieCommunication;
import io.micrometer.core.annotation.Timed;
import io.micronaut.scheduling.annotation.Scheduled;
import io.micronaut.tracing.annotation.NewSpan;
import io.opentelemetry.api.trace.Span;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * La ronde des sondes : à intervalle régulier, la station interroge ses sondes voisines par la baie de
 * communication (ép. 7-8), sans que personne ne le demande.
 * <p>
 * {@code fixedDelay} et pas {@code fixedRate} : une ronde peut durer (relances et disjoncteur de l'ép. 8). Le délai
 * court à partir de la fin de la ronde précédente, les rondes ne s'empilent pas.
 */
@Singleton
public class RondeDesSondes {

    private static final Logger LOG = LoggerFactory.getLogger(RondeDesSondes.class);

    private final BaieCommunication baie;
    private final Clock horloge;
    private final AtomicInteger compteur = new AtomicInteger();
    private volatile Ronde derniere;

    public RondeDesSondes(BaieCommunication baie, Clock horloge) {
        this.baie = baie;
        this.horloge = horloge;
    }

    @Scheduled(fixedDelay = "${station.horloge.ronde-sondes}", initialDelay = "${station.horloge.ronde-sondes}")
    @NewSpan("ronde-des-sondes")
    @Timed(value = "station.ronde.sondes", description = "Durée des rondes des sondes")
    void ronde() {
        Instant debut = Instant.now(horloge);
        int sondes = baie.releves().size();
        Ronde ronde = new Ronde(compteur.incrementAndGet(), debut,
                Duration.between(debut, Instant.now(horloge)).toMillis(), sondes, Thread.currentThread().getName());
        derniere = ronde;
        Span.current().setAttribute("station.sondes.au-rapport", sondes);
        LOG.info("Ronde n°{} : {} sonde(s) au rapport en {} ms", ronde.numero(), sondes, ronde.dureeMs());
    }

    public EtatHorloge etat() {
        return new EtatHorloge(compteur.get(), derniere);
    }
}
