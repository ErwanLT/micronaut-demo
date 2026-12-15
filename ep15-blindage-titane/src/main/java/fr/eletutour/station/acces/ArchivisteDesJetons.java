package fr.eletutour.station.acces;

import fr.eletutour.station.badge.MembreEquipage;
import fr.eletutour.station.badge.RegistreEquipage;
import io.micronaut.context.annotation.Property;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.security.errors.IssuingAnAccessTokenErrorCode;
import io.micronaut.security.errors.OauthErrorResponseException;
import io.micronaut.security.token.event.RefreshTokenGeneratedEvent;
import io.micronaut.security.token.refresh.RefreshTokenPersistence;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;

/**
 * Garde les jetons de rafraîchissement, et les reconnaît quand on les présente sur {@code /oauth/access_token}.
 * <p>
 * Sans un bean {@link RefreshTokenPersistence}, Micronaut Security n'expose pas {@code /oauth/access_token} :
 * il ne saurait pas dire si un jeton présenté a été révoqué.
 */
@Singleton
public class ArchivisteDesJetons implements RefreshTokenPersistence {

    private final RegistreJetons jetons;
    private final RegistreEquipage equipage;
    private final Scheduler bloquant;
    private final Clock horloge;
    private final Duration dureeRafraichissement;

    public ArchivisteDesJetons(RegistreJetons jetons, RegistreEquipage equipage,
                               @Named(TaskExecutors.BLOCKING) ExecutorService executor, Clock horloge,
                               @Property(name = "station.acces.duree-rafraichissement") Duration dureeRafraichissement) {
        this.jetons = jetons;
        this.equipage = equipage;
        this.bloquant = Schedulers.fromExecutorService(executor);
        this.horloge = horloge;
        this.dureeRafraichissement = dureeRafraichissement;
    }

    @Override
    public void persistToken(RefreshTokenGeneratedEvent evenement) {
        jetons.save(new JetonRafraichissement(RegistreJetons.empreinte(evenement.getRefreshToken()),
                evenement.getAuthentication().getName(), false, Instant.now(horloge)));
    }

    @Override
    public Publisher<Authentication> getAuthentication(String jeton) {
        return Mono.fromCallable(() -> reconnaitre(jeton)).subscribeOn(bloquant);
    }

    private Authentication reconnaitre(String jeton) {
        JetonRafraichissement archive = jetons.findById(RegistreJetons.empreinte(jeton))
                .orElseThrow(() -> refus("jeton de rafraîchissement inconnu"));
        if (archive.revoque()) {
            throw refus("jeton de rafraîchissement révoqué");
        }
        if (archive.creeLe().plus(dureeRafraichissement).isBefore(Instant.now(horloge))) {
            throw refus("jeton de rafraîchissement expiré");
        }
        // Les rôles sont relus dans le registre : un rôle retiré depuis la connexion ne revient pas avec le jeton.
        MembreEquipage membre = equipage.findById(archive.identifiant())
                .orElseThrow(() -> refus("membre d'équipage inconnu"));
        return Authentication.build(membre.identifiant(), membre.listeRoles());
    }

    private static OauthErrorResponseException refus(String raison) {
        return new OauthErrorResponseException(IssuingAnAccessTokenErrorCode.INVALID_GRANT, raison, null);
    }
}
