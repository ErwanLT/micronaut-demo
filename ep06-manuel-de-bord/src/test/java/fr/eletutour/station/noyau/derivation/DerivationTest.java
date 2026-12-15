package fr.eletutour.station.noyau.derivation;

import fr.eletutour.station.noyau.energie.ReacteurFusion;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(startApplication = false)
class DerivationTest {

    @Inject
    JournalDeBordDerivation journal;

    @Inject
    ReacteurFusion reacteur;

    @Inject
    DiagnosticCircuit diagnostic;

    @BeforeEach
    void reset() {
        journal.effacer();
    }

    @Test
    void beforeAfterReturningEtAfter() {
        String nom = reacteur.nom();

        assertEquals("Réacteur à fusion", nom);
        assertEquals(
                List.of(
                        "BEFORE ReacteurFusion.nom",
                        "AFTER_RETURNING ReacteurFusion.nom=Réacteur à fusion",
                        "AFTER ReacteurFusion.nom"),
                journal.journal());
    }

    @Test
    void methodeSansRetourNAffichePasDeValeur() {
        diagnostic.reinitialiser();

        assertEquals(
                List.of(
                        "BEFORE DiagnosticCircuit.reinitialiser",
                        "AFTER_RETURNING DiagnosticCircuit.reinitialiser",
                        "AFTER DiagnosticCircuit.reinitialiser"),
                journal.journal());
    }

    @Test
    void beforeAfterThrowingEtAfter() {
        assertThrows(IllegalStateException.class, () -> diagnostic.exploser());

        assertEquals(
                List.of(
                        "BEFORE DiagnosticCircuit.exploser",
                        "AFTER_THROWING DiagnosticCircuit.exploser!IllegalStateException",
                        "AFTER DiagnosticCircuit.exploser"),
                journal.journal());
    }

    @Test
    void uneErreurPasseAussiParAfterThrowing() {
        assertThrows(AssertionError.class, () -> diagnostic.surchauffer());

        assertEquals(
                List.of(
                        "BEFORE DiagnosticCircuit.surchauffer",
                        "AFTER_THROWING DiagnosticCircuit.surchauffer!AssertionError",
                        "AFTER DiagnosticCircuit.surchauffer"),
                journal.journal());
    }

    @Test
    void laClasseEstIntercepteeALaCompilation() {
        assertTrue(reacteur.getClass().getName().contains("$Intercepted"),
                "la classe devrait être une sous-classe générée à la compilation, pas un proxy dynamique : " + reacteur.getClass().getName());
        assertTrue(diagnostic.getClass().getName().contains("$Intercepted"),
                "la classe devrait être une sous-classe générée à la compilation, pas un proxy dynamique : " + diagnostic.getClass().getName());
    }

    @Test
    void chaqueAppelEstJournalise() {
        diagnostic.ping();
        reacteur.puissanceKw();

        assertEquals(
                List.of(
                        "BEFORE DiagnosticCircuit.ping",
                        "AFTER_RETURNING DiagnosticCircuit.ping=pong",
                        "AFTER DiagnosticCircuit.ping",
                        "BEFORE ReacteurFusion.puissanceKw",
                        "AFTER_RETURNING ReacteurFusion.puissanceKw=5000",
                        "AFTER ReacteurFusion.puissanceKw"),
                journal.journal());
    }

    @Test
    void unAppelInterneEstAussiIntercepte() {
        // Avec un proxy Spring, ping() appelé depuis la même instance échapperait à l'aspect.
        // Ici, la sous-classe générée redéfinit ping() : l'appel interne passe par la dérivation.
        diagnostic.pingInterne();

        assertEquals(
                List.of(
                        "BEFORE DiagnosticCircuit.ping",
                        "AFTER_RETURNING DiagnosticCircuit.ping=pong",
                        "AFTER DiagnosticCircuit.ping"),
                journal.journal());
    }
}
