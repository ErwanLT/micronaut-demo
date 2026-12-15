package fr.eletutour.station.geode;

import io.micronaut.serde.annotation.Serdeable;

/**
 * Une mesure faite sur l'échantillon. Une roche a une densité et une dureté, une glace une température et une
 * salinité, un gaz une pression : chaque échantillon porte les siennes, sans colonne vide pour les autres.
 */
@Serdeable
public record Mesure(String grandeur, double valeur, String unite) {
}
