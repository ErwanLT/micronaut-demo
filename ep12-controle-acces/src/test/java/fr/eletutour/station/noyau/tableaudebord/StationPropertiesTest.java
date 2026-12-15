package fr.eletutour.station.noyau.tableaudebord;

import io.micronaut.context.ApplicationContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@MicronautTest(startApplication = false)
class StationPropertiesTest {

    @Inject
    StationProperties station;

    @Test
    void litLaConfigurationParDefaut() {
        assertEquals("AOT-1", station.nom());
        assertEquals("Orbite basse terrestre", station.secteur());
        assertEquals(NiveauAlerte.VERT, station.niveauAlerte());
        assertEquals(2, station.sondesAuDecollage());
    }

    @Test
    void appliqueLaSurchargeDeLEnvironnementMission() {
        try (ApplicationContext ctx = ApplicationContext.run("mission")) {
            StationProperties enMission = ctx.getBean(StationProperties.class);
            assertEquals("AOT-1", enMission.nom());
            assertEquals("Orbite basse terrestre", enMission.secteur());
            assertEquals(NiveauAlerte.ORANGE, enMission.niveauAlerte());
            assertEquals(3, enMission.sondesAuDecollage());
        }
    }
}
