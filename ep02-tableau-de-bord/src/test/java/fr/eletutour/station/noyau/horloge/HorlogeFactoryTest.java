package fr.eletutour.station.noyau.horloge;

import io.micronaut.context.ApplicationContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(startApplication = false)
class HorlogeFactoryTest {

    @Inject
    ApplicationContext ctx;

    @Test
    void horlogeEstUnSingletonUtc() {
        // Clock.systemUTC() est une constante du JDK : comparer deux instances ne prouverait rien.
        // On vérifie donc la portée déclarée dans la définition générée.
        assertTrue(ctx.getBeanDefinition(Clock.class).isSingleton());
        assertEquals(ZoneOffset.UTC, ctx.getBean(Clock.class).getZone());
    }
}
