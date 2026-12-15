package fr.eletutour.station.telemetrie;

import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micrometer.core.instrument.MeterRegistry;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static fr.eletutour.station.badge.Badges.lyra;
import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(transactional = false)
class TelemetrieTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    MeterRegistry registre;

    private Map<String, Object> sante(HttpRequest<?> requete) {
        return client.toBlocking().retrieve(requete, Argument.mapOf(String.class, Object.class));
    }

    private double compte(String resultat) {
        var compteur = registre.find("station.amarrages").tag("resultat", resultat).counter();
        return compteur == null ? 0 : compteur.count();
    }

    private void amarrer(String immatriculation) {
        client.toBlocking().exchange(vega(client, HttpRequest.POST("/sas/amarrages",
                new DemandeAmarrage(immatriculation, "Cargo Balise", 3, LocalDate.now(ZoneOffset.UTC)))));
    }

    private void partir(String immatriculation) {
        client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/" + immatriculation)));
    }

    @Test
    void laSanteEstPubliqueSansLesDetails() {
        Map<String, Object> sante = sante(HttpRequest.GET("/health"));

        assertEquals("UP", sante.get("status"));
        assertFalse(sante.containsKey("details"), sante.toString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void lEquipageVoitLesDetailsDeSante() {
        Map<String, Object> details = (Map<String, Object>) sante(lyra(client, HttpRequest.GET("/health"))).get("details");

        assertTrue(details.containsKey("jdbc"), details.keySet().toString());
        Map<String, Object> boucliers = (Map<String, Object>) details.get("boucliers");
        assertEquals("UP", boucliers.get("status"));
        assertEquals(Map.of("disjoncteur", "CLOSED"), boucliers.get("details"));
    }

    @Test
    void lesSondesDeVieEtDePreparationExistent() {
        assertEquals(HttpStatus.OK, client.toBlocking().exchange(HttpRequest.GET("/health/liveness")).getStatus());
        assertEquals(HttpStatus.OK, client.toBlocking().exchange(HttpRequest.GET("/health/readiness")).getStatus());
    }

    @Test
    void lesAmarragesSontComptes() {
        String immatriculation = "BAL-" + (1000 + (int) (Math.random() * 9000));
        double acceptes = compte("accepte");
        double refuses = compte("refuse");

        amarrer(immatriculation);
        assertThrows(HttpClientResponseException.class, () -> amarrer(immatriculation));
        partir(immatriculation);

        assertEquals(acceptes + 1, compte("accepte"));
        assertEquals(refuses + 1, compte("refuse"));
    }

    @Test
    void lesQuaisOccupesSontMesures() {
        String immatriculation = "QUA-" + (1000 + (int) (Math.random() * 9000));
        double avant = registre.get("station.quais.occupes").gauge().value();

        amarrer(immatriculation);
        assertEquals(avant + 1, registre.get("station.quais.occupes").gauge().value());
        partir(immatriculation);

        assertEquals(avant, registre.get("station.quais.occupes").gauge().value());
        assertEquals(2, registre.get("station.quais.capacite").gauge().value());
    }

    @Test
    void prometheusLitLesMetriquesSansBadge() {
        amarrer("PRO-1042");
        partir("PRO-1042");

        String texte = client.toBlocking().retrieve(HttpRequest.GET("/prometheus"));

        assertTrue(texte.contains("station_amarrages_total{resultat=\"accepte\"}"), "compteur d'amarrages");
        assertTrue(texte.contains("station_quais_occupes "), "jauge des quais");
        // Une jauge nommée « station.quais.total » sortirait en « station_quais » : _total est réservé aux compteurs.
        assertTrue(texte.contains("station_quais_capacite 2.0"), "capacité du sas");
        assertTrue(texte.contains("http_server_requests_seconds_count{"), "requêtes HTTP, fournies par Micronaut");
    }
}
