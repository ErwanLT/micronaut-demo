package fr.eletutour.station.badge;

import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpHeaders;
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
import java.util.List;
import java.util.Map;

import static fr.eletutour.station.badge.Badges.lyra;
import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(transactional = false, rebuildContext = true)
class BadgeEquipageTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    RegistreEquipage registre;

    private HttpStatus statut(HttpRequest<?> requete) {
        try {
            return client.toBlocking().exchange(requete).getStatus();
        } catch (HttpClientResponseException e) {
            return e.getStatus();
        }
    }

    @Test
    void lEtatDeLaStationResteOuvertATous() {
        assertEquals(HttpStatus.OK, statut(HttpRequest.GET("/station/etat")));
    }

    @Test
    void sansBadgeLeSasDemandeDeSIdentifier() {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(HttpRequest.GET("/sas/amarrages")));

        assertEquals(HttpStatus.UNAUTHORIZED, e.getStatus());
        assertTrue(e.getResponse().getHeaders().get(HttpHeaders.WWW_AUTHENTICATE).startsWith("Basic"));
    }

    @Test
    void unMauvaisMotDePasseEstRefuse() {
        assertEquals(HttpStatus.UNAUTHORIZED,
                statut(HttpRequest.GET("/sas/amarrages").basicAuth(Badges.VEGA, "pas-le-bon")));
    }

    @Test
    void unInconnuEstRefuse() {
        assertEquals(HttpStatus.UNAUTHORIZED,
                statut(HttpRequest.GET("/sas/amarrages").basicAuth("orion", "orbite-basse-1")));
    }

    @Test
    void unMembreDEquipageConsulteLesQuais() {
        assertEquals(HttpStatus.OK, statut(lyra(HttpRequest.GET("/sas/amarrages"))));
    }

    @Test
    void seuleUneOfficiereDeQuaiAmarre() {
        DemandeAmarrage demande = new DemandeAmarrage("VEG-1042", "Cargo Vega", 4, LocalDate.now(ZoneOffset.UTC));

        assertEquals(HttpStatus.FORBIDDEN, statut(lyra(HttpRequest.POST("/sas/amarrages", demande))));
        assertEquals(HttpStatus.CREATED, statut(vega(HttpRequest.POST("/sas/amarrages", demande))));
    }

    @Test
    void leJournalEstReserveALEquipage() {
        assertEquals(HttpStatus.UNAUTHORIZED, statut(HttpRequest.GET("/archives/journal")));
        assertEquals(HttpStatus.OK, statut(lyra(HttpRequest.GET("/archives/journal"))));
    }

    @Test
    void leBadgeDitQuiEstLa() {
        Map<String, Object> badge = client.toBlocking().retrieve(lyra(HttpRequest.GET("/equipage/badge")),
                Argument.mapOf(String.class, Object.class));

        assertEquals(Map.of("identifiant", "lyra", "roles", List.of("EQUIPAGE")), badge);
    }

    @Test
    void leManuelDeBordResteOuvert() {
        assertEquals(HttpStatus.OK, statut(HttpRequest.GET("/swagger/station-aot-1-1.0.yml")));
    }

    @Test
    void lesMotsDePasseNeSontPasStockesEnClair() {
        String empreinte = registre.findById(Badges.VEGA).orElseThrow().empreinte();

        assertNotEquals(Badges.VEGA_MOT_DE_PASSE, empreinte);
        assertTrue(empreinte.startsWith("pbkdf2-sha256$600000$"), empreinte);
    }
}
