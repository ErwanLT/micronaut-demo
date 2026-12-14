package fr.eletutour.station.noyau;

import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest
class SequenceAllumageTest {

    @Inject
    SequenceAllumage sequence;

    @Test
    void etapesDansLOrdre() {
        List<String> etapes = sequence.etapes();
        assertEquals(4, etapes.size());
        assertTrue(etapes.getFirst().startsWith("Horloge"), etapes.getFirst());
        assertTrue(etapes.getLast().startsWith("Sondes"), etapes.getLast());
    }
}
