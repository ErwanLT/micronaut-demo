package fr.eletutour.station.oracula;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import jakarta.inject.Singleton;

import java.net.URI;

/** Un oracle muet est un service indisponible : 503, la station elle-même va bien. */
@Singleton
@Produces(MediaType.APPLICATION_JSON_PROBLEM)
class OracleMuetHandler implements ExceptionHandler<OracleMuetException, HttpResponse<ProblemeOracle>> {

    private static final URI TYPE = URI.create("https://station-aot1.example/problemes/oracle-muet");

    @Override
    public HttpResponse<ProblemeOracle> handle(HttpRequest request, OracleMuetException muet) {
        ProblemeOracle probleme = new ProblemeOracle(TYPE, "Oracle muet", HttpStatus.SERVICE_UNAVAILABLE.getCode(),
                muet.getMessage(), URI.create(request.getPath()));
        return HttpResponse.<ProblemeOracle>status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_JSON_PROBLEM_TYPE)
                .body(probleme);
    }
}
