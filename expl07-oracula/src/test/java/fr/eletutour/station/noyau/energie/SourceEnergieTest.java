package fr.eletutour.station.noyau.energie;

import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@MicronautTest(startApplication = false)
class SourceEnergieTest {

    @Inject
    SourceEnergie sourceParDefaut;

    @Inject
    @Named("secours")
    SourceEnergie secours;

    @Test
    void sourceParDefautEstLeReacteur() {
        assertInstanceOf(ReacteurFusion.class, sourceParDefaut);
        assertEquals(5000, sourceParDefaut.puissanceKw());
    }

    @Test
    void qualifieurSecoursDonneLesPanneaux() {
        assertInstanceOf(PanneauxSolaires.class, secours);
        assertEquals(300, secours.puissanceKw());
    }
}
