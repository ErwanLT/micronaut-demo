package fr.eletutour.station.noyau.energie;

/**
 * Une source d'énergie de la station.
 * <p>
 * Deux implémentations existent : sans qualifieur, Micronaut injecte celle marquée {@code @Primary}.
 */
public interface SourceEnergie {

    String nom();

    int puissanceKw();
}
