package fr.eletutour.station.horloge;

import fr.eletutour.station.acces.JetonRafraichissement;
import fr.eletutour.station.acces.RegistreJetons;
import fr.eletutour.station.archives.CategorieJournal;
import fr.eletutour.station.archives.JournalDeBordRepository;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import io.micronaut.context.annotation.Property;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * L'horloge de mission, avec des intervalles raccourcis : une ronde toutes les 200 ms, le ménage chaque seconde,
 * une escale de 300 ms.
 */
@MicronautTest(transactional = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Property(name = "station.horloge.ronde-sondes", value = "200ms")
@Property(name = "station.horloge.menage-jetons", value = "* * * * * *")
@Property(name = "station.sas.duree-escale", value = "300ms")
class HorlogeMissionTest implements TestPropertyProvider {

    @Inject
    @Client("/")
    HttpClient client;

    /** La ronde appelle le simulateur de sondes embarqué : il faut connaître le port de la station à l'avance. */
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

    @Inject
    RegistreJetons jetons;

    @Inject
    JournalDeBordRepository journal;

    private static void attendre(String quoi, Duration delai, BooleanSupplier condition) throws InterruptedException {
        Instant limite = Instant.now().plus(delai);
        while (Instant.now().isBefore(limite)) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        fail("toujours pas au bout de " + delai.toMillis() + " ms : " + quoi);
    }

    private Map<String, Object> horloge() {
        return client.toBlocking().retrieve(HttpRequest.GET("/station/horloge"), Argument.mapOf(String.class, Object.class));
    }

    private boolean auJournal(String extrait) {
        return journal.findByCategorieOrderByHorodatageDesc(CategorieJournal.AMARRAGE).stream()
                .anyMatch(e -> e.message().contains(extrait));
    }

    private static String immatriculation() {
        return "HOR-" + (1000 + (int) (Math.random() * 9000));
    }

    @Test
    @SuppressWarnings("unchecked")
    void laRondeDesSondesPasseToutSeule() throws InterruptedException {
        attendre("deux rondes", Duration.ofSeconds(5), () -> ((Number) horloge().get("rondes")).intValue() >= 2);

        Map<String, Object> ronde = (Map<String, Object>) horloge().get("derniereRonde");
        assertEquals(3, ronde.get("sondesAuRapport"), "ALPHA, BETA et GAMMA");
        // Pas sur la boucle d'événements de Netty : sur le pool dédié aux tâches planifiées.
        assertTrue(((String) ronde.get("fil")).startsWith("scheduled-executor-thread"), (String) ronde.get("fil"));
    }

    @Test
    void leMenageRetireLesJetonsRevoquesEtExpires() throws InterruptedException {
        Instant maintenant = Instant.now();
        String revoque = "menage-revoque-" + UUID.randomUUID();
        String expire = "menage-expire-" + UUID.randomUUID();
        String valide = "menage-valide-" + UUID.randomUUID();
        jetons.save(new JetonRafraichissement(revoque, "vega", true, maintenant));
        jetons.save(new JetonRafraichissement(expire, "vega", false, maintenant.minus(Duration.ofDays(31))));
        jetons.save(new JetonRafraichissement(valide, "vega", false, maintenant.minus(Duration.ofDays(29))));

        attendre("le passage du ménage", Duration.ofSeconds(3),
                () -> !jetons.existsById(revoque) && !jetons.existsById(expire));

        assertTrue(jetons.existsById(valide), "un jeton de 29 jours est encore valide");
    }

    @Test
    void uneEscaleTermineeEstSignaleeAuJournal() throws InterruptedException {
        String immatriculation = immatriculation();
        client.toBlocking().exchange(vega(client, HttpRequest.POST("/sas/amarrages",
                new DemandeAmarrage(immatriculation, "Cargo Horloge", 3, LocalDate.now(ZoneOffset.UTC)))));

        attendre("le rappel de fin d'escale", Duration.ofSeconds(3), () -> auJournal("fin d'escale de " + immatriculation));

        client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/" + immatriculation)));
    }

    @Test
    void unDepartAnnuleLeRappelDEscale() throws InterruptedException {
        String immatriculation = immatriculation();
        client.toBlocking().exchange(vega(client, HttpRequest.POST("/sas/amarrages",
                new DemandeAmarrage(immatriculation, "Navette Pressée", 2, LocalDate.now(ZoneOffset.UTC)))));
        client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/" + immatriculation)));

        Thread.sleep(800);

        assertFalse(auJournal("fin d'escale de " + immatriculation), "le vaisseau est parti avant la fin de l'escale");
    }
}
