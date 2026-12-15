package fr.eletutour.station.telemetrie;

import io.micronaut.context.annotation.Property;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static fr.eletutour.station.badge.Badges.lyra;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Les sondes voisines ne répondent plus (personne n'écoute sur ce port) : le disjoncteur s'ouvre, la station est
 * dégradée mais sert toujours.
 */
@MicronautTest(transactional = false)
@Property(name = "micronaut.http.services.sondes-voisines.url", value = "http://localhost:1")
class BoucliersSanteTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    @SuppressWarnings("unchecked")
    void desSondesInjoignablesDegradentLaStationSansLaCouper() {
        client.toBlocking().exchange(HttpRequest.GET("/baie/releves"));

        HttpResponse<Map<String, Object>> reponse = client.toBlocking().exchange(
                lyra(client, HttpRequest.GET("/health")), Argument.mapOf(String.class, Object.class));

        assertEquals(HttpStatus.OK, reponse.getStatus(), "dégradée, pas hors service");
        Map<String, Object> sante = reponse.body();
        Map<String, Object> boucliers = (Map<String, Object>) ((Map<String, Object>) sante.get("details")).get("boucliers");
        assertEquals("DEGRADE", boucliers.get("status"));
        assertEquals(Map.of("disjoncteur", "OPEN"), boucliers.get("details"));
        // L'agrégat compare d'abord le drapeau « opérationnel » : DEGRADE et UP le sont tous deux, l'agrégat reste UP.
        assertEquals("UP", sante.get("status"));
    }
}
