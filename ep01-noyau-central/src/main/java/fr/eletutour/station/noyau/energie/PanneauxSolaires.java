package fr.eletutour.station.noyau.energie;

import jakarta.inject.Named;
import jakarta.inject.Singleton;

/**
 * La source de secours : il faut la demander explicitement avec {@code @Named("secours")}.
 */
@Singleton
@Named("secours")
public class PanneauxSolaires implements SourceEnergie {

    @Override
    public String nom() {
        return "Panneaux solaires";
    }

    @Override
    public int puissanceKw() {
        return 300;
    }
}
