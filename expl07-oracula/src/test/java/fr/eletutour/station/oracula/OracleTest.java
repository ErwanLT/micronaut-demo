package fr.eletutour.station.oracula;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import fr.eletutour.station.archives.ArchivisteDeBord;
import fr.eletutour.station.archives.CategorieJournal;
import io.micronaut.context.annotation.Property;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(transactional = false)
@Property(name = "oracula.test.oracle-scripte", value = "true")
class OracleTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    OracleScripte modele;

    @Inject
    ArchivisteDeBord archiviste;

    private String consulter(String question) {
        Map<?, ?> reponse = client.toBlocking().retrieve(
                HttpRequest.POST("/oracle", Map.of("question", question)), Map.class);
        return (String) reponse.get("reponse");
    }

    @Test
    void lOracleConsulteLesArchivesParUnOutil() {
        String vaisseau = "ORION-" + UUID.randomUUID().toString().substring(0, 4);
        archiviste.consigner(CategorieJournal.AMARRAGE, "Vaisseau " + vaisseau + " amarré au quai 2");
        modele.demanderraOutil("entreesDeLaCategorie", "{\"categorie\": \"AMARRAGE\"}");

        String reponse = consulter("Quels vaisseaux se sont amarrés ?");

        assertTrue(reponse.contains("Vaisseau " + vaisseau + " amarré au quai 2"), reponse);
        assertEquals(2, modele.requetes().size(), "une demande d'outil, puis la réponse");
    }

    @Test
    void leModeleVoitLesOutilsEtLaConsigne() {
        modele.demanderraOutil("dernieresEntrees", "{\"nombre\": 3}");

        consulter("Que s'est-il passé récemment ?");

        ChatRequest premiere = modele.requetes().getFirst();
        assertTrue(premiere.messages().getFirst() instanceof SystemMessage consigne
                && consigne.text().contains("journal de bord"), premiere.messages().getFirst().toString());
        ToolSpecification categorie = premiere.toolSpecifications().stream()
                .filter(outil -> outil.name().equals("entreesDeLaCategorie")).findFirst().orElseThrow();
        assertTrue(categorie.description().contains("ALLUMAGE, AMARRAGE ou EQUIPAGE"), categorie.description());
        assertTrue(categorie.parameters().properties().containsKey("categorie"), categorie.parameters().toString());
    }

    @Test
    void uneCategorieInconnueEstExpliqueeAuModele() {
        modele.demanderraOutil("entreesDeLaCategorie", "{\"categorie\": \"RUINES\"}");

        String reponse = consulter("Que disent les archives sur les ruines ?");

        assertTrue(reponse.contains("catégorie inconnue « RUINES » : ALLUMAGE, AMARRAGE ou EQUIPAGE"), reponse);
    }

    @Test
    void leNombreDEntreesEstBorne() {
        modele.demanderraOutil("dernieresEntrees", "{\"nombre\": 500}");

        String reponse = consulter("Tout le journal, s'il te plaît.");

        assertTrue(reponse.contains("entre 1 et 20 entrées, pas 500"), reponse);
    }

    @Test
    void chaqueConsultationRepartDeZero() {
        modele.demanderraOutil("dernieresEntrees", "{\"nombre\": 1}");
        consulter("Question secrète du commandant");

        modele.demanderraOutil("dernieresEntrees", "{\"nombre\": 1}");
        consulter("Question d'un autre membre d'équipage");

        String vuParLeModele = modele.requetes().getFirst().messages().toString();
        assertTrue(!vuParLeModele.contains("Question secrète du commandant"),
                "la question précédente a fuité dans la consultation suivante : " + vuParLeModele);
    }

    @Test
    void uneQuestionVideEstRefusee() {
        HttpClientResponseException refus = assertThrows(HttpClientResponseException.class,
                () -> consulter("  "));

        assertEquals(HttpStatus.BAD_REQUEST, refus.getStatus());
    }
}
