package fr.eletutour.station.noyau.tableaudebord;

import io.micronaut.context.ApplicationContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BadgeDeMissionTest {

    @Test
    void absentSansEnvironnementMission() {
        try (ApplicationContext ctx = ApplicationContext.run()) {
            assertFalse(ctx.containsBean(BadgeDeMission.class));
        }
    }

    @Test
    void presentAvecEnvironnementMission() {
        try (ApplicationContext ctx = ApplicationContext.run("mission")) {
            assertTrue(ctx.containsBean(BadgeDeMission.class));
            assertEquals("ORBIS-1", ctx.getBean(BadgeDeMission.class).nom());
        }
    }
}
