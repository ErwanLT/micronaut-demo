package fr.eletutour.station.noyau.energie;

import io.micronaut.context.annotation.Primary;
import jakarta.inject.Singleton;

/**
 * La source principale : injectée partout où l'on demande une {@link SourceEnergie} sans préciser laquelle.
 */
@Singleton
@Primary
public class ReacteurFusion implements SourceEnergie {

    @Override
    public String nom() {
        return "Réacteur à fusion";
    }

    @Override
    public int puissanceKw() {
        return 5000;
    }
}
