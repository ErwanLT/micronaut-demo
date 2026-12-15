package fr.eletutour.station.sas.controller;

import fr.eletutour.station.sas.dto.EtatStation;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest
class StationControllerTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    void exposeLEtatDeLaStation() {
        EtatStation etat = client.toBlocking().retrieve(HttpRequest.GET("/station/etat"), EtatStation.class);

        assertEquals("AOT-1", etat.nom());
        assertEquals("Orbite basse terrestre", etat.secteur());
        assertEquals("Réacteur à fusion", etat.sourcePrincipale());
        assertEquals(5000, etat.puissanceKw());
        assertEquals("Panneaux solaires", etat.sourceSecours());
        assertTrue(etat.supportVieActif());
        assertEquals(2, etat.sondesLancees().size());
    }

    @Test
    void renvoieDuJson() {
        String json = client.toBlocking().retrieve(HttpRequest.GET("/station/etat"));

        assertTrue(json.contains("\"nom\":\"AOT-1\""));
        assertTrue(json.contains("\"niveauAlerte\":\"VERT\""));
        assertTrue(json.contains("\"sondesLancees\""));
    }
}
