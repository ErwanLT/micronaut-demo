package fr.eletutour.station.noyau.survie;

import fr.eletutour.station.noyau.energie.ReacteurFusion;
import io.micronaut.context.ApplicationContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(startApplication = false)
class SupportVieTest {

    @Inject
    SupportVie supportVie;

    @Test
    void miseSousTensionAuDemarrage() {
        assertTrue(supportVie.estActif());
        assertInstanceOf(ReacteurFusion.class, supportVie.source());
    }

    @Test
    void miseEnVeilleALArret() {
        SupportVie supportVieIsole;
        try (ApplicationContext ctx = ApplicationContext.run()) {
            supportVieIsole = ctx.getBean(SupportVie.class);
            assertTrue(supportVieIsole.estActif());
        }
        assertFalse(supportVieIsole.estActif());
    }
}
