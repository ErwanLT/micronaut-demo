package fr.eletutour.station.manuel;

import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.json.JsonMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le manuel de bord est écrit pendant la compilation : on le relit dans le classpath, puis par HTTP.
 */
@MicronautTest
class ManuelDeBordTest {

    static final String SPEC = "META-INF/swagger/station-aot-1-1.0.yml";

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    JsonMapper json;

    @SuppressWarnings("unchecked")
    private static <T> T chemin(Map<String, Object> racine, String... cles) {
        Object courant = racine;
        for (String cle : cles) {
            assertNotNull(courant, "chemin interrompu avant " + cle);
            courant = ((Map<String, Object>) courant).get(cle);
        }
        return (T) courant;
    }

    private static Map<String, Object> specification() throws IOException {
        try (InputStream in = ManuelDeBordTest.class.getClassLoader().getResourceAsStream(SPEC)) {
            assertNotNull(in, "la spécification doit être dans le classpath : " + SPEC);
            return new Yaml().load(in);
        }
    }

    @Test
    void laSpecificationEstGenereeALaCompilation() throws IOException {
        Map<String, Object> spec = specification();

        assertEquals("Station AOT-1", chemin(spec, "info", "title"));
        assertEquals("1.0", chemin(spec, "info", "version"));
        assertNotNull(chemin(spec, "paths", "/station/etat", "get"));
        assertNotNull(chemin(spec, "paths", "/sas/amarrages", "post"));
        assertNotNull(chemin(spec, "paths", "/sas/amarrages/{immatriculation}", "delete"));
    }

    @Test
    void lesContraintesDeValidationSontDocumentees() throws IOException {
        Map<String, Object> demande = chemin(specification(), "components", "schemas", "DemandeAmarrage");

        assertEquals("[A-Z]{3}-\\d{4}", chemin(demande, "properties", "immatriculation", "pattern"));
        assertEquals(1, (int) chemin(demande, "properties", "equipage", "minimum"));
        assertEquals(12, (int) chemin(demande, "properties", "equipage", "maximum"));
        assertEquals(40, (int) chemin(demande, "properties", "nomVaisseau", "maxLength"));
        List<String> requis = chemin(demande, "required");
        assertTrue(requis.containsAll(List.of("immatriculation", "nomVaisseau", "derniereDesinfection")), requis.toString());
    }

    @Test
    void lesReponsesDErreurSontDocumentees() throws IOException {
        Map<String, Object> reponses = chemin(specification(), "paths", "/sas/amarrages", "post", "responses");

        assertEquals("#/components/schemas/Amarrage",
                chemin(reponses, "201", "content", "application/json", "schema", "$ref"));
        assertEquals("#/components/schemas/ProblemeValidation",
                chemin(reponses, "400", "content", "application/problem+json", "schema", "$ref"));
        assertEquals("#/components/schemas/ProblemeAmarrage",
                chemin(reponses, "409", "content", "application/problem+json", "schema", "$ref"));
    }

    @Test
    void laSpecificationEstServieParLeSas() {
        HttpResponse<String> reponse = client.toBlocking()
                .exchange(HttpRequest.GET("/swagger/station-aot-1-1.0.yml"), String.class);

        assertEquals(HttpStatus.OK, reponse.getStatus());
        assertTrue(reponse.body().contains("title: Station AOT-1"));
    }

    @Test
    void swaggerUiEstServi() {
        String page = client.toBlocking().retrieve(HttpRequest.GET("/swagger-ui/index.html"));

        assertTrue(page.contains("swagger-ui"), page);
        assertTrue(page.contains("station-aot-1-1.0.yml"), page);
    }

    @Test
    void lesSchemasDErreurSontDecrits() throws IOException {
        Map<String, Object> schemas = chemin(specification(), "components", "schemas");

        Map<String, Object> amarrage = chemin(schemas, "ProblemeAmarrage", "properties");
        assertTrue(amarrage.keySet().containsAll(
                List.of("type", "title", "status", "detail", "instance", "immatriculation")), amarrage.toString());
        Map<String, Object> validation = chemin(schemas, "ProblemeValidation", "properties");
        assertEquals("array", chemin(validation, "violations", "type"));
    }

    @Test
    void laJavadocInterneNeFuitPasDansLeManuel() throws IOException {
        // Sans @Schema(description), le processeur recopie la Javadoc du record, détails internes compris.
        assertEquals("Demande d'amarrage présentée au sas par un vaisseau.",
                chemin(specification(), "components", "schemas", "DemandeAmarrage", "description"));
    }

    @Test
    void leManuelDecritLaVraieReponseDeValidation() throws IOException {
        // On provoque un vrai 400, et on compare ses champs à ceux que le manuel annonce.
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class, () -> client.toBlocking()
                .exchange(vega(client, HttpRequest.POST("/sas/amarrages", Map.of("immatriculation", "vega"))), String.class));
        Map<String, Object> reponse = json.readValue(e.getResponse().getBody(String.class).orElseThrow(),
                Argument.mapOf(String.class, Object.class));
        Map<String, Object> annonce = chemin(specification(), "components", "schemas", "ProblemeValidation", "properties");

        assertEquals(annonce.keySet(), reponse.keySet());
        List<Map<String, Object>> violations = chemin(reponse, "violations");
        Map<String, Object> violationAnnoncee = chemin(specification(),
                "components", "schemas", "ProblemeValidation.Violation", "properties");
        assertEquals(violationAnnoncee.keySet(), violations.get(0).keySet());
    }

    @Test
    void leBadgeEstDecritDansLeManuel() throws IOException {
        Map<String, Object> spec = specification();

        assertEquals(Map.of("type", "http", "scheme", "bearer", "bearerFormat", "JWT",
                        "description", "Jeton d'accès obtenu sur /login avec son badge d'équipage."),
                chemin(spec, "components", "securitySchemes", "badge"));
    }

    @Test
    void lesRoutesProtegeesDemandentLeBadge() throws IOException {
        Map<String, Object> spec = specification();
        List<Map<String, List<String>>> badge = List.of(Map.of("badge", List.of()));

        for (String[] route : new String[][]{
                {"/sas/amarrages", "get"}, {"/sas/amarrages", "post"}, {"/sas/amarrages/{immatriculation}", "delete"},
                {"/archives/journal", "get"}, {"/archives/journal", "post"}, {"/equipage/badge", "get"}}) {
            String nom = route[1] + " " + route[0];
            assertEquals(badge, chemin(spec, "paths", route[0], route[1], "security"), nom);
            assertNotNull(chemin(spec, "paths", route[0], route[1], "responses", "401"), nom + " : 401");
        }
        // 403 : seulement là où un rôle précis est exigé.
        assertNotNull(chemin(spec, "paths", "/sas/amarrages", "post", "responses", "403"));
        assertNotNull(chemin(spec, "paths", "/sas/amarrages/{immatriculation}", "delete", "responses", "403"));
        assertNotNull(chemin(spec, "paths", "/archives/journal", "get", "responses", "403"));
    }

    @Test
    void laConnexionEstDecriteDansLeManuel() throws IOException {
        Map<String, Object> spec = specification();

        assertNotNull(chemin(spec, "paths", "/login", "post"), "POST /login");
        assertNotNull(chemin(spec, "paths", "/oauth/access_token", "post"), "POST /oauth/access_token");
    }

    @Test
    void lesRoutesOuvertesNeDemandentRien() throws IOException {
        Map<String, Object> spec = specification();

        assertNull(chemin(spec, "paths", "/station/etat", "get", "security"));
        assertNull(chemin(spec, "paths", "/baie/releves", "get", "security"));
        assertNull(chemin(spec, "paths", "/login", "post", "security"));
    }
}
