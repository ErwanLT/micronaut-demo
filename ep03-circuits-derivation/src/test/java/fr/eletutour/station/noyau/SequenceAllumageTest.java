package fr.eletutour.station.noyau;

import fr.eletutour.station.noyau.tableaudebord.BadgeDeMission;
import io.micronaut.context.ApplicationContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(startApplication = false)
class SequenceAllumageTest {

    @Inject
    SequenceAllumage sequenceAllumage;

    @Test
    void etapesDansLOrdre() {
        assertEquals(5, sequenceAllumage.etapes().size());
        assertTrue(sequenceAllumage.etapes().get(0).startsWith("Station AOT-1"));
        assertTrue(sequenceAllumage.etapes().get(0).contains("alerte VERT"));
        assertTrue(sequenceAllumage.etapes().get(0).contains("canal UHF-1"));
        assertTrue(sequenceAllumage.etapes().get(1).startsWith("Horloge"));
        assertTrue(sequenceAllumage.etapes().get(4).startsWith("Sondes lancées : "));
        // 2 sondes = 2 UUID séparés par une virgule
        String sondes = sequenceAllumage.etapes().get(4);
        assertEquals(2, sondes.split(", ").length);
    }

    @Test
    void pasDeBadgeDeMissionParDefaut() {
        assertFalse(sequenceAllumage.etapes().stream().anyMatch(e -> e.startsWith("Mission : ")));
    }

    @Test
    void valeurParDefautDuCanal() {
        assertEquals("UHF-1", sequenceAllumage.canalCommunication());
    }

    @Test
    void canalSurchargeParLaConfiguration() {
        try (ApplicationContext ctx = ApplicationContext.run(Map.of("station.canal-communication", "VHF-2"))) {
            assertEquals("VHF-2", ctx.getBean(SequenceAllumage.class).canalCommunication());
        }
    }

    @Test
    void profilMissionSurchargeLeTableauDeBord() {
        try (ApplicationContext ctx = ApplicationContext.run("mission")) {
            SequenceAllumage sequence = ctx.getBean(SequenceAllumage.class);
            assertTrue(ctx.containsBean(BadgeDeMission.class));
            assertEquals("ORBIS-1", ctx.getBean(BadgeDeMission.class).nom());
            assertEquals(3, sequence.station().sondesAuDecollage());
            assertTrue(sequence.etapes().get(0).contains("alerte ORANGE"));
            assertTrue(sequence.etapes().stream().anyMatch(e -> e.equals("Mission : ORBIS-1")));
            String sondes = sequence.etapes().stream().filter(e -> e.startsWith("Sondes lancées : ")).findFirst().orElseThrow();
            assertEquals(3, sondes.substring("Sondes lancées : ".length()).split(", ").length);
        }
    }
}
