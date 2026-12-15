package fr.eletutour.station.geode;

import io.micronaut.data.annotation.Embeddable;
import io.micronaut.serde.annotation.Serdeable;

/**
 * Où l'échantillon a été prélevé. {@link Embeddable} : rangé dans le document de l'échantillon, et connu de
 * Micronaut Data, qui peut alors écrire une requête sur {@code site.secteur}.
 */
@Embeddable
@Serdeable
public record Site(String secteur, int profondeurMetres) {
}
