package fr.eletutour.station.noyau.exploration;

import fr.eletutour.station.noyau.survie.SupportVie;
import io.micronaut.context.ApplicationContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

@MicronautTest(startApplication = false)
class SondeTest {

    @Inject
    Sonde premiereSonde;

    @Inject
    Sonde secondeSonde;

    @Inject
    ApplicationContext ctx;

    @Test
    void chaqueInjectionDonneUneNouvelleSonde() {
        assertNotSame(premiereSonde, secondeSonde);
        assertNotEquals(premiereSonde.identifiant(), secondeSonde.identifiant());
    }

    @Test
    void supportVieResteUnique() {
        assertSame(ctx.getBean(SupportVie.class), ctx.getBean(SupportVie.class));
    }
}
