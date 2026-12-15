package fr.eletutour.station.noyau;

import fr.eletutour.station.noyau.energie.SourceEnergie;
import fr.eletutour.station.sas.controller.AmarrageController;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micronaut.core.beans.BeanIntrospection;
import jakarta.validation.constraints.Pattern;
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

    @Test
    void contraintesReleveesALaCompilation() {
        // Les contraintes de DemandeAmarrage sont recopiées dans l'introspection générée, regex comprise.
        BeanIntrospection<DemandeAmarrage> introspection = BeanIntrospection.getIntrospection(DemandeAmarrage.class);
        assertEquals("[A-Z]{3}-\\d{4}", introspection.getRequiredProperty("immatriculation", String.class)
                .stringValue(Pattern.class, "regexp").orElseThrow());
    }

    @Test
    void validationDesParametresParInterception() {
        // Le @Pattern sur un paramètre du contrôleur passe par un intercepteur, comme la dérivation de l'ép. 3.
        assertTrue(ctx.getBean(AmarrageController.class).getClass().getName().contains("$Intercepted"));
    }
}
