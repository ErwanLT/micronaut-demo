package fr.eletutour.station.tempestas;

import io.micronaut.core.annotation.Nullable;
import jakarta.inject.Singleton;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/**
 * La vigie météo : elle numérote les bulletins et les diffuse à tous les abonnés.
 * <p>
 * Le {@link Sinks} rejoue les {@value #MEMOIRE} derniers bulletins à chaque nouvel abonné. Un client qui revient
 * après une coupure envoie le numéro du dernier bulletin reçu ({@code Last-Event-ID}) : il reçoit ceux qui ont suivi,
 * puis le direct, sans trou et sans doublon.
 */
@Singleton
public class VigieMeteo {

    static final int MEMOIRE = 50;

    private final AtomicLong compteur = new AtomicLong();
    private final Sinks.Many<Bulletin> diffusion = Sinks.many().replay().limit(MEMOIRE);
    private final Clock horloge;

    public VigieMeteo(Clock horloge) {
        this.horloge = horloge;
    }

    /** Émet un bulletin. {@code synchronized} : la numérotation et l'ordre de diffusion restent les mêmes. */
    public synchronized Bulletin emettre(int ventKmh) {
        Bulletin bulletin = new Bulletin(compteur.incrementAndGet(), ventKmh, Bulletin.alertePour(ventKmh),
                Instant.now(horloge));
        diffusion.emitNext(bulletin, Sinks.EmitFailureHandler.FAIL_FAST);
        return bulletin;
    }

    public long dernierNumero() {
        return compteur.get();
    }

    /**
     * Les bulletins postérieurs à {@code dernierRecu} : le rattrapage, puis le direct. Sans {@code dernierRecu},
     * seulement le direct.
     */
    public Flux<Bulletin> depuis(@Nullable Long dernierRecu) {
        long seuil = dernierRecu != null ? dernierRecu : compteur.get();
        return diffusion.asFlux().filter(bulletin -> bulletin.numero() > seuil);
    }
}
