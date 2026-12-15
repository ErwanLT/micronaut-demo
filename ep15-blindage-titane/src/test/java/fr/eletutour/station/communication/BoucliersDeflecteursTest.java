package fr.eletutour.station.communication;

import fr.eletutour.station.voisinage.PluieDeMeteorites;
import io.micronaut.context.ApplicationContext;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.json.JsonMapper;
import io.micronaut.retry.CircuitState;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Les boucliers face à une sonde distante qui tombe en panne à la demande.
 * <p>
 * {@code rebuildContext} : chaque test repart avec un disjoncteur fermé et une mémoire vide.
 */
@MicronautTest(rebuildContext = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BoucliersDeflecteursTest implements TestPropertyProvider {

    private EmbeddedServer sondeDistante;
    private PluieDeMeteorites meteorites;

    @Inject
    BaieCommunication baie;

    @Inject
    JsonMapper json;

    @Inject
    @Client("/")
    HttpClient client;

    @Override
    public Map<String, String> getProperties() {
        sondeDistante = ApplicationContext.run(EmbeddedServer.class, Map.of("micronaut.server.port", "-1"));
        meteorites = sondeDistante.getApplicationContext().getBean(PluieDeMeteorites.class);
        return Map.of(
                "micronaut.http.services.sondes-voisines.url", sondeDistante.getURL().toString(),
                // Des boucliers rapides pour les tests : 2 nouvelles tentatives, 10 ms d'écart, réarmement en 300 ms.
                "station.baie.bouclier.tentatives", "2",
                "station.baie.bouclier.delai", "10ms",
                "station.baie.bouclier.rearmement", "300ms");
    }

    @AfterAll
    void arreterLaSondeDistante() {
        sondeDistante.close();
    }

    @BeforeEach
    void cielDegage() {
        meteorites.calmer();
    }

    @Test
    void uneSondeSaineRepondDuPremierCoup() {
        assertTrue(baie.releve("ALPHA").isPresent());
        assertEquals(1, meteorites.appels("ALPHA"));
    }

    @Test
    void lesNouvellesTentativesAbsorbentUnePanneBreve() {
        meteorites.declencher(2);

        Optional<Releve> releve = baie.releve("ALPHA");

        assertTrue(releve.isPresent(), "la troisième tentative doit passer");
        assertEquals(3, meteorites.appels("ALPHA"), "1 appel + 2 nouvelles tentatives");
        assertTrue(releve.get().horodatage().isAfter(java.time.Instant.now().minusSeconds(5)), "relevé frais");
    }

    @Test
    void sansMemoireLeRepliNeRenvoieRien() {
        meteorites.declencher(100);

        assertEquals(Optional.empty(), baie.releve("ALPHA"));
        assertEquals(3, meteorites.appels("ALPHA"));
    }

    @Test
    void leRepliRenvoieLeDernierReleveConnu() {
        Releve frais = baie.releve("ALPHA").orElseThrow();
        meteorites.declencher(100);

        assertEquals(Optional.of(frais), baie.releve("ALPHA"));
    }

    @Test
    void leDisjoncteurSOuvreEtNAppellePlusLaSonde() {
        meteorites.declencher(100);
        baie.releve("ALPHA");
        int appelsAvant = meteorites.appels("ALPHA");

        baie.releve("ALPHA");
        baie.releve("ALPHA");

        assertEquals(CircuitState.OPEN, baie.etatBouclier());
        assertEquals(appelsAvant, meteorites.appels("ALPHA"), "disjoncteur ouvert : la sonde n'est plus sollicitée");
    }

    @Test
    void leDisjoncteurSeRearmeQuandLaSondeRevient() throws InterruptedException {
        meteorites.declencher(100);
        baie.releve("ALPHA");
        assertEquals(CircuitState.OPEN, baie.etatBouclier());

        meteorites.calmer();
        Thread.sleep(400);

        assertTrue(baie.releve("ALPHA").isPresent());
        assertEquals(CircuitState.CLOSED, baie.etatBouclier());
    }

    @Test
    void leDisjoncteurEstCommunAToutesLesSondes() {
        // Un seul disjoncteur par méthode : la panne d'ALPHA coupe aussi BETA, pourtant saine.
        meteorites.declencher(100);
        baie.releve("ALPHA");
        meteorites.calmer();

        assertEquals(Optional.empty(), baie.releve("BETA"));
        assertEquals(0, meteorites.appels("BETA"), "BETA n'a même pas été appelée");
    }

    @Test
    void leVoyantDuBouclierEstVisibleParHttp() throws IOException {
        meteorites.declencher(100);
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().retrieve(HttpRequest.GET("/baie/releves/ALPHA")));

        // Sans relevé en mémoire, le pupitre ne dit pas « sonde inconnue » (404) mais « injoignable » (503).
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
        Map<String, Object> probleme = json.readValue(e.getResponse().getBody(String.class).orElseThrow(),
                Argument.mapOf(String.class, Object.class));
        assertEquals(Map.of(
                        "type", "https://station-aot1.example/problemes/sondes-injoignables",
                        "title", "Sondes injoignables",
                        "status", 503,
                        "detail", "sonde ALPHA injoignable, aucun relevé en mémoire",
                        "instance", "/baie/releves/ALPHA",
                        "indicatif", "ALPHA"),
                probleme);
        assertEquals("{\"disjoncteur\":\"OPEN\"}", client.toBlocking().retrieve(HttpRequest.GET("/baie/bouclier")));
    }
}
