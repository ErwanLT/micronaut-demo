package fr.eletutour.station.sas.controller;

import fr.eletutour.station.sas.dto.Amarrage;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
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

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le sas en quarantaine : chaque test démarre une station neuve, donc des quais libres.
 */
@MicronautTest(rebuildContext = true)
class AmarrageControllerTest {

    private static final LocalDate AUJOURD_HUI = LocalDate.now(ZoneOffset.UTC);

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    JsonMapper json;

    private HttpResponse<Amarrage> demander(DemandeAmarrage demande) {
        return client.toBlocking().exchange(vega(client, HttpRequest.POST("/sas/amarrages", demande)), Amarrage.class);
    }

    private HttpClientResponseException refus(Object demande) {
        return assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(vega(client, HttpRequest.POST("/sas/amarrages", demande)), String.class));
    }

    private static DemandeAmarrage cargo(String immatriculation) {
        return new DemandeAmarrage(immatriculation, "Cargo Vega", 4, AUJOURD_HUI.minusDays(3));
    }

    @Test
    void uneDemandeValideObtientUnQuai() {
        HttpResponse<Amarrage> reponse = demander(cargo("VEG-1042"));

        assertEquals(HttpStatus.CREATED, reponse.getStatus());
        Amarrage amarrage = reponse.body();
        assertEquals(1, amarrage.quai());
        assertEquals("VEG-1042", amarrage.immatriculation());
        assertEquals(List.of(amarrage),
                client.toBlocking().retrieve(vega(client, HttpRequest.GET("/sas/amarrages")),
                        Argument.listOf(Amarrage.class)));
    }

    @Test
    void lesContraintesJakartaRefusentLaDemande() {
        HttpClientResponseException e = refus(new DemandeAmarrage("vega", " ", 0, AUJOURD_HUI));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals("application/problem+json", e.getResponse().getContentType().orElseThrow().toString());
        String corps = e.getResponse().getBody(String.class).orElseThrow();
        assertTrue(corps.contains("\"title\":\"Constraint Violation\""), corps);
        assertTrue(corps.contains("demande.immatriculation"), corps);
        assertTrue(corps.contains("demande.nomVaisseau"), corps);
        assertTrue(corps.contains("demande.equipage"), corps);
    }

    @Test
    void laContrainteMaisonRefuseUneDesinfectionTropAncienne() {
        HttpClientResponseException e = refus(
                new DemandeAmarrage("VEG-1042", "Cargo Vega", 4, AUJOURD_HUI.minusDays(31)));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        String corps = e.getResponse().getBody(String.class).orElseThrow();
        assertTrue(corps.contains("demande.derniereDesinfection"), corps);
        assertTrue(corps.contains("désinfection de plus de 30 jours"), corps);
    }

    @Test
    void uneDesinfectionDatantDeTrenteJoursPasseEncore() {
        assertEquals(HttpStatus.CREATED,
                demander(new DemandeAmarrage("VEG-1042", "Cargo Vega", 4, AUJOURD_HUI.minusDays(30))).getStatus());
    }

    @Test
    void unVaisseauNePeutPasSAmarrerDeuxFois() throws IOException {
        demander(cargo("VEG-1042"));

        HttpClientResponseException e = refus(cargo("VEG-1042"));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertEquals("application/problem+json", e.getResponse().getContentType().orElseThrow().toString());
        // On relit le JSON en Map pour vérifier sa forme exacte, pas seulement des fragments.
        Map<String, Object> probleme = json.readValue(e.getResponse().getBody(String.class).orElseThrow(),
                Argument.mapOf(String.class, Object.class));
        assertEquals(Map.of(
                        "type", "https://station-aot1.example/problemes/amarrage-refuse",
                        "title", "Amarrage refusé",
                        "status", 409,
                        "detail", "le vaisseau VEG-1042 est déjà amarré",
                        "instance", "/sas/amarrages",
                        "immatriculation", "VEG-1042"),
                probleme);
    }

    @Test
    void plusDeQuaiLibre() {
        demander(cargo("VEG-1042"));
        demander(cargo("ORI-0007"));

        HttpClientResponseException e = refus(cargo("LYR-3310"));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        assertTrue(e.getResponse().getBody(String.class).orElseThrow().contains("aucun quai libre"));
    }

    @Test
    void unDepartLibereLeQuai() {
        demander(cargo("VEG-1042"));
        demander(cargo("ORI-0007"));

        HttpResponse<?> depart = client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/VEG-1042")));

        assertEquals(HttpStatus.NO_CONTENT, depart.getStatus());
        assertEquals(1, demander(cargo("LYR-3310")).body().quai());
    }

    @Test
    void leParametreDeCheminEstValideAussi() {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/inconnu"))));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertTrue(e.getResponse().getBody(String.class).orElseThrow().contains("immatriculation"));
    }

    @Test
    void unDepartInconnuRenvoie404() throws IOException {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/ZZZ-0000"))));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        assertEquals("application/problem+json", e.getResponse().getContentType().orElseThrow().toString());
        // Un refus métier explique ce qui se passe : pas un simple {"type":"about:blank","status":404}.
        Map<String, Object> probleme = json.readValue(e.getResponse().getBody(String.class).orElseThrow(),
                Argument.mapOf(String.class, Object.class));
        assertEquals(Map.of(
                        "type", "https://station-aot1.example/problemes/vaisseau-absent",
                        "title", "Vaisseau absent",
                        "status", 404,
                        "detail", "aucun vaisseau ZZZ-0000 à quai",
                        "instance", "/sas/amarrages/ZZZ-0000",
                        "immatriculation", "ZZZ-0000"),
                probleme);
    }
}
