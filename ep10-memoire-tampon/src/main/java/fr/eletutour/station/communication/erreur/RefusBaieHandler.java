package fr.eletutour.station.communication.erreur;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import jakarta.inject.Singleton;

import java.net.URI;

/**
 * Traduit les refus de la baie en réponse {@code application/problem+json}.
 */
@Singleton
@Produces(MediaType.APPLICATION_JSON_PROBLEM)
public class RefusBaieHandler implements ExceptionHandler<RefusBaie, HttpResponse<ProblemeBaie>> {

    @Override
    public HttpResponse<ProblemeBaie> handle(HttpRequest request, RefusBaie refus) {
        ProblemeBaie probleme = new ProblemeBaie(refus.type(), refus.titre(), refus.statut().getCode(),
                refus.getMessage(), URI.create(request.getPath()), refus.indicatif());
        return HttpResponse.<ProblemeBaie>status(refus.statut())
                .contentType(MediaType.APPLICATION_JSON_PROBLEM_TYPE)
                .body(probleme);
    }
}
