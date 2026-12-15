package fr.eletutour.station.tempestas;

import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.StreamingHttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.http.client.sse.SseClient;
import io.micronaut.http.sse.Event;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Les bulletins de tempête en Server-Sent Events.
 * <p>
 * Chaque connexion reçoit d'abord un événement {@code veille} qui dit où en est la vigie : le test attend cet
 * événement avant d'émettre, sinon il ne saurait pas si l'abonnement est en place côté serveur.
 */
@MicronautTest
class BulletinsTempeteTest {

    private static final Argument<Map<String, Object>> DONNEES = Argument.mapOf(String.class, Object.class);

    @Inject
    @Client("/")
    SseClient sse;

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    @Client("/")
    StreamingHttpClient flux;

    @Test
    void unAbonneRecoitLesBulletinsEmisApresSaConnexion() throws InterruptedException {
        BlockingQueue<Event<Map<String, Object>>> recus = ecouter(HttpRequest.GET("/tempete/bulletins"));
        Event<Map<String, Object>> veille = recus.poll(5, TimeUnit.SECONDS);
        assertNotNull(veille);
        assertEquals("veille", veille.getName());

        Bulletin emis = emettre(250);

        Event<Map<String, Object>> recu = recus.poll(5, TimeUnit.SECONDS);
        assertNotNull(recu, "le bulletin n'est pas arrivé");
        assertEquals("bulletin", recu.getName());
        assertEquals(String.valueOf(emis.numero()), recu.getId());
        assertEquals("TEMPÊTE", recu.getData().get("alerte"));
        assertEquals(250, recu.getData().get("ventKmh"));
    }

    @Test
    void unAbonneQuiRevientRecoitCeQuIlAManque() {
        Bulletin dernierRecu = emettre(40);
        Bulletin manque1 = emettre(120);
        Bulletin manque2 = emettre(30);

        List<Event<Map<String, Object>>> rattrapage = Flux.from(sse.eventStream(
                        HttpRequest.GET("/tempete/bulletins").header("Last-Event-ID", String.valueOf(dernierRecu.numero())),
                        DONNEES))
                .filter(e -> "bulletin".equals(e.getName()))
                .take(2)
                .collectList()
                .block(Duration.ofSeconds(5));

        assertEquals(List.of(String.valueOf(manque1.numero()), String.valueOf(manque2.numero())),
                rattrapage.stream().map(Event::getId).toList());
        assertEquals("COUP DE VENT", rattrapage.getFirst().getData().get("alerte"));
    }

    @Test
    void laVeilleDitOuEnEstLaVigie() {
        Bulletin dernier = emettre(10);

        Event<Map<String, Object>> veille = Flux.from(sse.eventStream(HttpRequest.GET("/tempete/bulletins"), DONNEES))
                .blockFirst(Duration.ofSeconds(5));

        assertEquals("veille", veille.getName());
        assertEquals(dernier.numero(), ((Number) veille.getData().get("dernierBulletin")).longValue());
    }

    @Test
    void leFluxEstServiEnTextEventStream() {
        // Le flux ne se termine jamais : on lit les en-têtes de la réponse au premier morceau reçu.
        HttpResponse<?> reponse = Flux.from(flux.exchangeStream(HttpRequest.GET("/tempete/bulletins")
                .accept(MediaType.TEXT_EVENT_STREAM_TYPE))).blockFirst(Duration.ofSeconds(5));

        assertEquals(MediaType.TEXT_EVENT_STREAM_TYPE, reponse.getContentType().orElseThrow());
    }

    @Test
    void unVentNegatifEstRefuse() {
        HttpClientResponseException refus = assertThrows(HttpClientResponseException.class,
                () -> client.toBlocking().exchange(HttpRequest.POST("/tempete/bulletins", Map.of("ventKmh", -5))));

        assertEquals(HttpStatus.BAD_REQUEST, refus.getStatus());
    }

    private BlockingQueue<Event<Map<String, Object>>> ecouter(HttpRequest<?> requete) {
        BlockingQueue<Event<Map<String, Object>>> recus = new LinkedBlockingQueue<>();
        Flux.from(sse.eventStream(requete, DONNEES)).subscribe(recus::add);
        return recus;
    }

    private Bulletin emettre(int ventKmh) {
        return client.toBlocking().retrieve(HttpRequest.POST("/tempete/bulletins", Map.of("ventKmh", ventKmh)),
                Bulletin.class);
    }
}
