package fr.eletutour.station.acces;

import io.micronaut.http.HttpRequest;
import io.micronaut.runtime.ApplicationConfiguration;
import io.micronaut.security.authentication.WwwAuthenticateChallengeProvider;
import jakarta.inject.Singleton;

/**
 * Dit au client, sur un 401, comment s'identifier : avec un jeton Bearer (RFC 6750, section 3).
 * <p>
 * Micronaut Security fournit ce défi pour Basic, pas pour Bearer : sans cette classe, un 401 n'a pas d'en-tête
 * {@code WWW-Authenticate}.
 */
@Singleton
public class DefiBearer implements WwwAuthenticateChallengeProvider<HttpRequest<?>> {

    private final String defi;

    public DefiBearer(ApplicationConfiguration application) {
        this.defi = "Bearer realm=\"" + application.getName().orElse("station") + "\"";
    }

    @Override
    public String getWwwAuthenticateChallenge(HttpRequest<?> requete) {
        return defi;
    }
}
