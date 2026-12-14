package fr.eletutour.station.noyau.tableaudebord;

import io.micronaut.context.annotation.ConfigurationProperties;

/**
 * Les réglages du tableau de bord, lus depuis {@code application.yml} (préfixe {@code station}).
 */
@ConfigurationProperties("station")
public record StationProperties(String nom, String secteur, NiveauAlerte niveauAlerte, int sondesAuDecollage) {
}
