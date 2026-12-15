package fr.eletutour.station.echo;

import io.micronaut.configuration.kafka.annotation.KafkaListener;
import io.micronaut.configuration.kafka.annotation.OffsetReset;
import io.micronaut.configuration.kafka.annotation.Topic;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le relais d'Écho, contre un vrai Kafka et un vrai PostgreSQL démarrés par Test Resources.
 * Tout est asynchrone : les tests attendent que la transmission arrive, avec une limite de temps.
 */
@MicronautTest(transactional = false)
class RelaisEchoTest {

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    EmetteurStation emetteur;

    @Inject
    TransmissionsRecues recues;

    @Inject
    RecepteurEcho recepteur;

    @Inject
    QuarantaineDeTest quarantaine;

    @Test
    void uneTransmissionEstAccepteeSansAttendreEcho() {
        HttpResponse<Map<String, String>> reponse = client.toBlocking().exchange(HttpRequest.POST(
                "/echo/transmissions", Map.of("emetteur", "AOT-1", "contenu", "Relevé orbital 42")), argumentMap());

        assertEquals(HttpStatus.ACCEPTED, reponse.status());
        UUID id = UUID.fromString(reponse.body().get("id"));
        TransmissionRecue recue = attendre(() -> recues.findById(id));
        assertEquals("Relevé orbital 42", recue.contenu());
    }

    @Test
    void uneTransmissionRecueDeuxFoisNEstArchiveeQuUneFois() throws InterruptedException {
        Transmission doublon = new Transmission(UUID.randomUUID(), "AOT-1", "Bulletin en double", Instant.now());

        emetteur.transmettre(doublon.emetteur(), doublon);
        emetteur.transmettre(doublon.emetteur(), doublon);
        Transmission temoin = new Transmission(UUID.randomUUID(), "AOT-1", "Témoin", Instant.now());
        emetteur.transmettre(temoin.emetteur(), temoin);

        // Même émetteur, même partition : quand le témoin est archivé, les deux doublons ont été traités.
        attendre(() -> recues.findById(temoin.id()));
        assertEquals(1, recues.countById(doublon.id()));
        // La seconde livraison est ignorée, pas refusée : elle ne doit pas finir en quarantaine.
        assertEquals(null, quarantaine.attendre(doublon.id(), 3), "le doublon est parti en quarantaine");
    }

    @Test
    void uneTransmissionBrouilleePartEnQuarantaineApresTroisEssais() throws InterruptedException {
        Transmission brouillee = new Transmission(UUID.randomUUID(), "SONDE-9", "### parasites ###", Instant.now());

        emetteur.transmettre(brouillee.emetteur(), brouillee);

        ConsumerRecord<String, Transmission> rejetee = quarantaine.attendre(brouillee.id(), 20);
        assertNotNull(rejetee, "la transmission brouillée n'est jamais arrivée en quarantaine");
        assertEquals("SONDE-9", rejetee.key());
        assertEquals(TransmissionBrouilleeException.class.getName(), entete(rejetee, "micronaut-kafka-exception-class"));
        assertEquals("transmissions", entete(rejetee, "micronaut-kafka-original-topic"),
                "l'origine est le topic principal, pas le dernier topic de reprise");
        assertEquals(3, recepteur.essais(brouillee.id()), "un premier essai et deux reprises");
        assertTrue(recues.findById(brouillee.id()).isEmpty());
    }

    private static String entete(ConsumerRecord<?, ?> rejetee, String nom) {
        return new String(rejetee.headers().lastHeader(nom).value(), java.nio.charset.StandardCharsets.UTF_8);
    }

    private static io.micronaut.core.type.Argument<Map<String, String>> argumentMap() {
        return io.micronaut.core.type.Argument.mapOf(String.class, String.class);
    }

    private static <T> T attendre(Supplier<Optional<T>> lecture) {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < limite) {
            Optional<T> valeur = lecture.get();
            if (valeur.isPresent()) {
                return valeur.get();
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("rien d'arrivé en 20 s");
    }

    /** Écoute la file de quarantaine, comme le ferait l'équipe qui inspecte les transmissions rejetées. */
    @KafkaListener(groupId = "test-quarantaine", offsetReset = OffsetReset.EARLIEST)
    static class QuarantaineDeTest {

        private final BlockingQueue<ConsumerRecord<String, Transmission>> rejetees = new LinkedBlockingQueue<>();

        @Topic("transmissions.quarantaine")
        void recevoir(ConsumerRecord<String, Transmission> rejetee) {
            rejetees.add(rejetee);
        }

        ConsumerRecord<String, Transmission> attendre(UUID id, int secondes) throws InterruptedException {
            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(secondes);
            while (System.nanoTime() < limite) {
                ConsumerRecord<String, Transmission> rejetee = rejetees.poll(100, TimeUnit.MILLISECONDS);
                if (rejetee != null && rejetee.value().id().equals(id)) {
                    return rejetee;
                }
            }
            return null;
        }
    }
}
