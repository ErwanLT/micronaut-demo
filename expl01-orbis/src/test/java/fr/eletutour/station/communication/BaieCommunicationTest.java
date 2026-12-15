package fr.eletutour.station.communication;

import io.micronaut.context.ApplicationContext;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.json.JsonMapper;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * La baie de communication contre une vraie sonde distante : un second serveur, démarré pour le test,
 * sur un autre port. La station ne sait pas qu'il s'agit d'elle-même.
 */
@MicronautTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BaieCommunicationTest implements TestPropertyProvider {

    private EmbeddedServer sondeDistante;

    @Inject
    SondesVoisinesClient sondes;

    @Inject
    JsonMapper json;

    @Inject
    @Client("/")
    HttpClient client;

    @Override
    public Map<String, String> getProperties() {
        sondeDistante = ApplicationContext.run(EmbeddedServer.class, Map.of("micronaut.server.port", "-1"));
        return Map.of("micronaut.http.services.sondes-voisines.url", sondeDistante.getURL().toString());
    }

    @AfterAll
    void arreterLaSondeDistante() {
        sondeDistante.close();
    }

    @Test
    void leClientDeclaratifInterrogeUneSonde() {
        Releve releve = sondes.releve("ALPHA").orElseThrow();

        assertEquals("ALPHA", releve.indicatif());
        assertTrue(releve.temperatureK() > 0);
    }

    @Test
    void uneSondeInconnueDonneUnOptionalVide() {
        assertEquals(Optional.empty(), sondes.releve("OMEGA"));
    }

    @Test
    void lImplementationEstGenereeALaCompilation() {
        assertTrue(sondes.getClass().getName().contains("$Intercepted"), sondes.getClass().getName());
    }

    @Test
    void laBaieRassembleLesRelevesDesSondesConfigurees() {
        List<Releve> releves = client.toBlocking()
                .retrieve(HttpRequest.GET("/baie/releves"), Argument.listOf(Releve.class));

        assertEquals(List.of("ALPHA", "BETA", "GAMMA"), releves.stream().map(Releve::indicatif).toList());
    }

    @Test
    void laBaieRelaieUnReleve() {
        Releve releve = client.toBlocking().retrieve(HttpRequest.GET("/baie/releves/BETA"), Releve.class);

        assertEquals("BETA", releve.indicatif());
    }

    @Test
    void laBaieRepond404PourUneSondeInconnue() throws IOException {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(HttpRequest.GET("/baie/releves/OMEGA")));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        assertEquals("application/problem+json", e.getResponse().getContentType().orElseThrow().toString());
        Map<String, Object> probleme = json.readValue(e.getResponse().getBody(String.class).orElseThrow(),
                Argument.mapOf(String.class, Object.class));
        assertEquals(Map.of(
                        "type", "https://station-aot1.example/problemes/sonde-inconnue",
                        "title", "Sonde inconnue",
                        "status", 404,
                        "detail", "aucune sonde OMEGA en orbite",
                        "instance", "/baie/releves/OMEGA",
                        "indicatif", "OMEGA"),
                probleme);
    }
}
