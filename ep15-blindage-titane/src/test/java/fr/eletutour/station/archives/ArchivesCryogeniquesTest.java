package fr.eletutour.station.archives;

import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micronaut.context.ApplicationContext;
import io.micronaut.core.type.Argument;
import io.micronaut.data.annotation.Query;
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

import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Les archives contre une vraie base PostgreSQL, démarrée dans Docker par Test Resources.
 * <p>
 * La base est partagée par tous les tests du module : chaque test pose ses propres repères au lieu de compter
 * les lignes de toute la table.
 */
@MicronautTest(transactional = false)
class ArchivesCryogeniquesTest {

    @Inject
    JournalDeBordRepository journal;

    @Inject
    ArchivisteDeBord archiviste;

    @Inject
    ApplicationContext ctx;

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    void leRepositoryEnregistreEtRelit() {
        EntreeJournal enregistree = journal.save(EntreeJournal.nouvelle(CategorieJournal.EQUIPAGE, "test-relecture"));

        assertTrue(enregistree.id() != null, "l'identifiant est attribué par la base");
        assertEquals("test-relecture", journal.findById(enregistree.id()).orElseThrow().message());
    }

    @Test
    void laSequenceDAllumageEstArchivee() {
        List<EntreeJournal> allumage = journal.findByCategorieOrderByHorodatageDesc(CategorieJournal.ALLUMAGE);

        assertTrue(allumage.size() >= 5, "les 5 étapes du démarrage au moins");
        assertTrue(allumage.get(0).message().startsWith("Sondes lancées : "), allumage.get(0).message());
    }

    @Test
    void unAmarrageEtUnDepartSontArchives() {
        String immatriculation = "ARC-" + (1000 + (int) (Math.random() * 9000));
        client.toBlocking().exchange(vega(client, HttpRequest.POST("/sas/amarrages", new DemandeAmarrage(
                immatriculation, "Cargo Vega", 4, LocalDate.now(ZoneOffset.UTC)))));
        client.toBlocking().exchange(vega(client, HttpRequest.DELETE("/sas/amarrages/" + immatriculation)));

        List<String> messages = journal.findByCategorieOrderByHorodatageDesc(CategorieJournal.AMARRAGE).stream()
                .map(EntreeJournal::message)
                .filter(m -> m.contains(immatriculation))
                .toList();
        assertEquals(List.of(immatriculation + " a quitté le quai 1",
                immatriculation + " (Cargo Vega) amarré au quai 1"), messages);
    }

    @Test
    void leJournalSeConsulteParCategorie() {
        // Par l'archiviste : depuis l'ép. 10, c'est lui qui invalide la mémoire tampon de la rubrique.
        archiviste.consigner(CategorieJournal.EQUIPAGE, "test-consultation");

        List<EntreeJournal> entrees = client.toBlocking().retrieve(
                vega(client, HttpRequest.GET("/archives/journal?categorie=EQUIPAGE")), Argument.listOf(EntreeJournal.class));

        assertTrue(entrees.stream().allMatch(e -> e.categorie() == CategorieJournal.EQUIPAGE));
        assertEquals("test-consultation", entrees.get(0).message(), "la plus récente en premier");
    }

    @Test
    void lEquipagePeutEcrireDansLeJournal() {
        EntreeJournal ecrite = client.toBlocking().retrieve(
                vega(client, HttpRequest.POST("/archives/journal", Map.of("message", "Ronde de nuit sans incident"))),
                EntreeJournal.class);

        assertEquals(CategorieJournal.EQUIPAGE, ecrite.categorie());
        assertEquals("Ronde de nuit sans incident", journal.findById(ecrite.id()).orElseThrow().message());
    }

    @Test
    void uneNoteVideEstRefusee() {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class, () -> client.toBlocking()
                .exchange(vega(client, HttpRequest.POST("/archives/journal", Map.of("message", " ")))));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void leSqlEstEcritALaCompilation() {
        String sql = ctx.getBeanDefinition(JournalDeBordRepository.class)
                .getRequiredMethod("findByCategorieOrderByHorodatageDesc", CategorieJournal.class)
                .stringValue(Query.class).orElseThrow();

        assertTrue(sql.startsWith("SELECT "), sql);
        assertTrue(sql.contains("FROM \"journal_de_bord\""), sql);
        assertTrue(sql.contains("ORDER BY"), sql);
    }
}
