package fr.eletutour.station.oracula;

import io.micronaut.serde.annotation.Serdeable;

import java.net.URI;

/** Le corps d'un refus de l'oracle, au format {@code application/problem+json} (RFC 9457). */
@Serdeable
public record ProblemeOracle(URI type, String title, int status, String detail, URI instance) {
}
