package fr.eletutour.station.sas.erreur;

import io.micronaut.serde.annotation.Serdeable;

import java.net.URI;

/**
 * Le corps d'un refus du sas, au format {@code application/problem+json} (RFC 9457).
 * <p>
 * Les cinq premiers champs sont ceux de la RFC. {@code immatriculation} est un membre d'extension : la RFC le place
 * au même niveau que les autres, ce que fait naturellement un record sérialisé par Serde.
 */
@Serdeable
public record ProblemeAmarrage(URI type, String title, int status, String detail, URI instance,
                               String immatriculation) {
}
