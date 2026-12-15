package fr.eletutour.station.noyau.energie;

import fr.eletutour.station.noyau.derivation.Derivation;
import io.micronaut.context.annotation.Primary;
import io.micronaut.context.annotation.Property;
import jakarta.inject.Singleton;

/**
 * La source principale : injectée partout où l'on demande une {@link SourceEnergie} sans préciser laquelle.
 * <p>
 * Son nom et sa puissance sont lus depuis la configuration ({@code station.reacteur.*}).
 */
@Singleton
@Primary
public class ReacteurFusion implements SourceEnergie {

    private final String nom;
    private final int puissanceKw;

    public ReacteurFusion(@Property(name = "station.reacteur.nom") String nom,
                          @Property(name = "station.reacteur.puissance-kw") int puissanceKw) {
        this.nom = nom;
        this.puissanceKw = puissanceKw;
    }

    @Override
    @Derivation
    public String nom() {
        return nom;
    }

    @Override
    @Derivation
    public int puissanceKw() {
        return puissanceKw;
    }
}
