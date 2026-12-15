package fr.eletutour.station.telemetrie;

import io.micronaut.context.annotation.Property;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.data.SpanData;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Les traces : une requête sur la baie traverse la station, son client HTTP et le simulateur de sondes. La ronde
 * planifiée (ép. 13), qui n'a pas de requête d'origine, ouvre sa propre trace.
 */
@MicronautTest(transactional = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Property(name = "station.horloge.ronde-sondes", value = "300ms")
class TracesTest implements TestPropertyProvider {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    InMemorySpanExporter spans;

    @Override
    public Map<String, String> getProperties() {
        try (ServerSocket socket = new ServerSocket(0)) {
            int port = socket.getLocalPort();
            return Map.of("micronaut.server.port", String.valueOf(port),
                    "micronaut.http.services.sondes-voisines.url", "http://localhost:" + port);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private SpanData attendre(String quoi, Predicate<SpanData> condition) throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(limite)) {
            Optional<SpanData> trouve = spans.getFinishedSpanItems().stream().filter(condition).findFirst();
            if (trouve.isPresent()) {
                return trouve.get();
            }
            Thread.sleep(50);
        }
        fail("aucun span : " + quoi + " parmi " + spans.getFinishedSpanItems().stream().map(SpanData::getName).toList());
        return null;
    }

    private List<SpanData> trace(String traceId) {
        return spans.getFinishedSpanItems().stream().filter(s -> s.getTraceId().equals(traceId)).toList();
    }

    @Test
    void uneRequeteSurLaBaieTraverseLaStationEtLesSondes() throws InterruptedException {
        client.toBlocking().retrieve(HttpRequest.GET("/baie/releves"));

        SpanData entree = attendre("GET /baie/releves côté serveur",
                s -> s.getKind() == SpanKind.SERVER && s.getName().equals("GET /baie/releves"));
        // Le simulateur a reçu les appels de la baie dans la même trace : le contexte a voyagé dans l'en-tête traceparent.
        attendre("un appel aux sondes dans la même trace", s -> s.getTraceId().equals(entree.getTraceId())
                && s.getKind() == SpanKind.SERVER && s.getName().startsWith("GET /voisinage/"));

        List<SpanData> trace = trace(entree.getTraceId());
        assertEquals(3, trace.stream().filter(s -> s.getKind() == SpanKind.CLIENT
                && s.getParentSpanId().equals(entree.getSpanId())).count(), "un appel par sonde suivie");
    }

    @Test
    void laRondeOuvreSaPropreTrace() throws InterruptedException {
        SpanData ronde = attendre("la ronde des sondes", 
                // Micronaut Tracing nomme le span « Classe.méthode#valeur de @NewSpan ».
                s -> s.getName().equals("RondeDesSondes.ronde#ronde-des-sondes"));

        assertFalse(ronde.getParentSpanContext().isValid(), "pas de requête d'origine : racine de sa trace");
        attendre("les appels de la ronde", s -> s.getTraceId().equals(ronde.getTraceId()) && s.getKind() == SpanKind.CLIENT);
        assertEquals(3, ronde.getAttributes().get(io.opentelemetry.api.common.AttributeKey.longKey("station.sondes.au-rapport")));
    }
}
