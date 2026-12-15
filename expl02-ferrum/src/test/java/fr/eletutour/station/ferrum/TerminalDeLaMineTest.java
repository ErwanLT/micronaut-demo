package fr.eletutour.station.ferrum;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le terminal de la mine de Ferrum : des pages HTML rendues côté serveur, contre PostgreSQL (Test Resources).
 * Les filons 1 à 3 sont posés par la migration V2.
 */
@MicronautTest(transactional = false)
class TerminalDeLaMineTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    void laMineSAfficheEnHtml() {
        HttpResponse<String> reponse = client.toBlocking().exchange("/mine", String.class);

        assertEquals("text/html;charset=utf-8", reponse.getContentType().orElseThrow().toString().replace(" ", "")
                .toLowerCase());
        String page = reponse.body();
        assertTrue(page.contains("<h1>Ferrum, poste d'extraction</h1>"), page);
        assertTrue(page.contains("Veine Rouille"), page);
        assertTrue(page.contains("Gisement Cobalt-7"), page);
    }

    @Test
    void uneExtractionAccepteeRedirigeVersLaMine() {
        int avant = extrait("Faille du Basalte");

        HttpResponse<String> reponse = client.toBlocking().exchange(formulaire("3", "12"), String.class);

        assertEquals(HttpStatus.SEE_OTHER, reponse.status());
        assertEquals("/mine", reponse.header("Location"));
        assertEquals(avant + 12, extrait("Faille du Basalte"));
    }

    @Test
    void unFilonEpuiseEstRefuseDansLaPage() {
        String page = refus(formulaire("1", "999"));

        // L'apostrophe du message est échappée, comme tout ce que le modèle insère dans la page.
        assertTrue(page.contains("<li>le filon Veine Rouille n&#x27;a plus que 9 t</li>"), page);
        assertTrue(page.contains("value=\"999\""), "le formulaire garde la saisie : " + page);
    }

    @Test
    void unTonnageIllisibleEstRefuseSansInjecterDeHtml() {
        String page = refus(formulaire("2", "<script>alert(1)</script>"));

        assertTrue(page.contains("&lt;script&gt;alert(1)&lt;/script&gt;"), page);
        assertFalse(page.contains("<script>alert(1)</script>"), page);
    }

    @Test
    void unTonnageNulEstRefuse() {
        assertTrue(refus(formulaire("2", "0")).contains("le tonnage doit être positif"));
    }

    @Test
    void unFilonInconnuEstRefuse() {
        assertTrue(refus(formulaire("42", "5")).contains("aucun filon 42 à Ferrum"));
    }

    private int extrait(String filon) {
        String page = client.toBlocking().retrieve("/mine");
        int ligne = page.indexOf(filon);
        int debut = page.indexOf("data-extrait=\"", ligne) + "data-extrait=\"".length();
        return Integer.parseInt(page.substring(debut, page.indexOf('"', debut)));
    }

    private String refus(HttpRequest<?> requete) {
        HttpClientResponseException refus = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(requete, String.class));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, refus.getStatus());
        assertTrue(refus.getResponse().getContentType().orElseThrow().toString().startsWith("text/html"));
        return refus.getResponse().getBody(String.class).orElseThrow();
    }

    private static HttpRequest<?> formulaire(String filon, String tonnes) {
        return HttpRequest.POST("/mine/extractions", Map.of("filon", filon, "tonnes", tonnes))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED);
    }
}
