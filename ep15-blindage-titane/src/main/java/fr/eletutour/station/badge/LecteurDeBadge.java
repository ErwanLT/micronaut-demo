package fr.eletutour.station.badge;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.security.authentication.AuthenticationFailureReason;
import io.micronaut.security.authentication.AuthenticationRequest;
import io.micronaut.security.authentication.AuthenticationResponse;
import io.micronaut.security.authentication.provider.HttpRequestExecutorAuthenticationProvider;
import jakarta.inject.Singleton;

import java.util.Optional;

/**
 * Le lecteur de badge du sas : vérifie un identifiant et un mot de passe contre le registre de l'équipage.
 * <p>
 * La lecture en base est bloquante : la variante {@code Executor} du fournisseur s'exécute sur le pool
 * {@code blocking}, pas sur la boucle d'événements de Netty.
 */
@Singleton
public class LecteurDeBadge<B> implements HttpRequestExecutorAuthenticationProvider<B> {

    /**
     * Empreinte d'un mot de passe aléatoire, oublié aussitôt : personne ne le connaît. Elle sert aux identifiants
     * inconnus. Calculée une fois hors de l'application (ép. 15) : la calculer au démarrage coûtait 700 ms au binaire
     * natif.
     */
    static final String EMPREINTE_LEURRE =
            "pbkdf2-sha256$600000$FKKOOFwFekAW/ayTPpyaEA==$gmEFfkBtYEq8cS9TC5eQhvDQem1AtuyQsmd/+0zAZlM=";

    private final RegistreEquipage registre;
    private final Empreintes empreintes;

    public LecteurDeBadge(RegistreEquipage registre, Empreintes empreintes) {
        this.registre = registre;
        this.empreintes = empreintes;
    }

    @Override
    public AuthenticationResponse authenticate(@Nullable HttpRequest<B> requete,
                                               AuthenticationRequest<String, String> badge) {
        Optional<MembreEquipage> membre = registre.findById(badge.getIdentity());
        if (membre.isEmpty()) {
            // Même calcul qu'avec un vrai membre : la durée de la réponse ne dit pas si l'identifiant existe.
            empreintes.correspond(badge.getSecret(), EMPREINTE_LEURRE);
            return AuthenticationResponse.failure(AuthenticationFailureReason.USER_NOT_FOUND);
        }
        if (!empreintes.correspond(badge.getSecret(), membre.get().empreinte())) {
            return AuthenticationResponse.failure(AuthenticationFailureReason.CREDENTIALS_DO_NOT_MATCH);
        }
        return AuthenticationResponse.success(membre.get().identifiant(), membre.get().listeRoles());
    }
}
