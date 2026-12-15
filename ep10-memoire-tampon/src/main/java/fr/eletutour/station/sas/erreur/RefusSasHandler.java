package fr.eletutour.station.sas.erreur;

import fr.eletutour.station.sas.service.RefusSas;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import jakarta.inject.Singleton;

import java.net.URI;

/**
 * Traduit tous les refus du sas en réponse {@code application/problem+json}.
 * <p>
 * Micronaut choisit le gestionnaire selon la hiérarchie de l'exception : celui-ci reçoit chaque sous-classe de
 * {@link RefusSas}. Les erreurs du framework (validation, 404 de route, 405, JSON illisible) sont mises au même
 * format par micronaut-problem-json.
 */
@Singleton
@Produces(MediaType.APPLICATION_JSON_PROBLEM)
public class RefusSasHandler implements ExceptionHandler<RefusSas, HttpResponse<ProblemeAmarrage>> {

    @Override
    public HttpResponse<ProblemeAmarrage> handle(HttpRequest request, RefusSas refus) {
        ProblemeAmarrage probleme = new ProblemeAmarrage(refus.type(), refus.titre(), refus.statut().getCode(),
                refus.getMessage(), URI.create(request.getPath()), refus.immatriculation());
        return HttpResponse.<ProblemeAmarrage>status(refus.statut())
                .contentType(MediaType.APPLICATION_JSON_PROBLEM_TYPE)
                .body(probleme);
    }
}
