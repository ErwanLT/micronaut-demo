package fr.eletutour.station.noyau;

import fr.eletutour.station.noyau.energie.SourceEnergie;
import io.micronaut.context.ApplicationContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Preuve que les définitions de beans sont produites à la compilation.
 */
@MicronautTest(startApplication = false)
class DefinitionsGenereesTest {

    @Inject
    ApplicationContext ctx;

    @Test
    void definitionsPresentesSansReflexion() {
        assertEquals(2, ctx.getBeanDefinitions(SourceEnergie.class).size());
        // La classe générée par micronaut-inject-java existe dans le bytecode compilé.
        assertDoesNotThrow(() -> Class.forName("fr.eletutour.station.noyau.energie.$ReacteurFusion$Definition"));
        assertDoesNotThrow(() -> Class.forName("fr.eletutour.station.noyau.$SequenceAllumage$Definition"));
    }

    @Test
    void codecsSerdeGeneresAlaCompilation() {
        // La présence de @Serdeable sur EtatStation doit produire les codecs Serde à la compilation.
        assertDoesNotThrow(() -> Class.forName("fr.eletutour.station.sas.dto.$EtatStation$Introspection"));
        assertTrue(ctx.getAllBeanDefinitions().stream()
                .anyMatch(definition -> definition.getBeanType().getName().contains("SerdeEtatStation")),
                "un codec Serde doit être généré à la compilation pour EtatStation");
    }
}
