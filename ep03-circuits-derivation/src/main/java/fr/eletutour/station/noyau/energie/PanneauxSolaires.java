package fr.eletutour.station.noyau.energie;

import fr.eletutour.station.noyau.derivation.Derivation;
import io.micronaut.context.annotation.Property;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

/**
 * La source de secours : il faut la demander explicitement avec {@code @Named("secours")}.
 * <p>
 * Son nom et sa puissance sont lus depuis la configuration ({@code station.panneaux.*}).
 */
@Singleton
@Named("secours")
public class PanneauxSolaires implements SourceEnergie {

    private final String nom;
    private final int puissanceKw;

    public PanneauxSolaires(@Property(name = "station.panneaux.nom") String nom,
                            @Property(name = "station.panneaux.puissance-kw") int puissanceKw) {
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
