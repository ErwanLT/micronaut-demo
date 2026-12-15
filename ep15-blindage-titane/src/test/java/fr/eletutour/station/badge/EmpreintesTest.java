package fr.eletutour.station.badge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmpreintesTest {

    private final Empreintes empreintes = new Empreintes();

    @Test
    void leBonMotDePasseCorrespond() {
        assertTrue(empreintes.correspond("orbite-basse-1", empreintes.empreinte("orbite-basse-1")));
    }

    @Test
    void unAutreMotDePasseNeCorrespondPas() {
        assertFalse(empreintes.correspond("orbite-basse-2", empreintes.empreinte("orbite-basse-1")));
    }

    @Test
    void deuxEmpreintesDuMemeMotDePasseDifferent() {
        assertNotEquals(empreintes.empreinte("orbite-basse-1"), empreintes.empreinte("orbite-basse-1"), "sel aléatoire");
    }

    @Test
    void uneEmpreinteMalFormeeNeCorrespondJamais() {
        assertFalse(empreintes.correspond("orbite-basse-1", "orbite-basse-1"));
    }
}
