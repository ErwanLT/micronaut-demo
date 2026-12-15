package fr.eletutour.station.tampon;

import com.github.benmanes.caffeine.cache.Cache;
import fr.eletutour.station.archives.ArchivisteDeBord;
import fr.eletutour.station.archives.CategorieJournal;
import fr.eletutour.station.archives.EntreeJournal;
import fr.eletutour.station.archives.JournalDeBordRepository;
import io.micronaut.cache.SyncCache;
import io.micronaut.context.ApplicationContext;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.inject.qualifiers.Qualifiers;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static fr.eletutour.station.badge.Badges.vega;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * La mémoire tampon, observée de l'extérieur : une écriture qui contourne l'archiviste (directement par le
 * repository) ne passe pas par le cache. Si la lecture ne la voit pas, c'est qu'elle a été servie par la mémoire
 * tampon, et non par la base.
 * <p>
 * {@code rebuildContext} : chaque test commence avec des caches vides.
 */
@MicronautTest(transactional = false, rebuildContext = true)
class MemoireTamponTest {

    @Inject
    ConsultationJournal consultation;

    @Inject
    ArchivisteDeBord archiviste;

    @Inject
    JournalDeBordRepository journal;

    @Inject
    ApplicationContext ctx;

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    void uneRubriqueLueDeuxFoisVientDeLaMemoireTampon() {
        List<EntreeJournal> premiere = consultation.rubrique(CategorieJournal.EQUIPAGE);
        journal.save(new EntreeJournal(null, Instant.now(), CategorieJournal.EQUIPAGE, "écrite en contournant l'archiviste"));

        assertEquals(premiere, consultation.rubrique(CategorieJournal.EQUIPAGE), "la seconde lecture ne voit pas la base");
    }

    @Test
    void lArchivisteInvalideLaRubriqueQuIlModifie() {
        consultation.rubrique(CategorieJournal.EQUIPAGE);
        archiviste.consigner(CategorieJournal.EQUIPAGE, "test-invalidation");

        assertEquals("test-invalidation", consultation.rubrique(CategorieJournal.EQUIPAGE).get(0).message());
    }

    @Test
    void lInvalidationNeToucheQueLaRubriqueConcernee() {
        List<EntreeJournal> equipage = consultation.rubrique(CategorieJournal.EQUIPAGE);
        journal.save(new EntreeJournal(null, Instant.now(), CategorieJournal.EQUIPAGE, "écrite en contournant l'archiviste"));
        archiviste.consigner(CategorieJournal.AMARRAGE, "test-autre-rubrique");

        assertEquals(equipage, consultation.rubrique(CategorieJournal.EQUIPAGE), "EQUIPAGE n'a pas été invalidée");
    }

    @Test
    void laDerniereEntreeEstDeposeeParLArchiviste() {
        EntreeJournal consignee = archiviste.consigner(CategorieJournal.EQUIPAGE, "test-depot");
        journal.save(new EntreeJournal(null, Instant.now(), CategorieJournal.EQUIPAGE, "plus récente, mais hors archiviste"));

        assertEquals(consignee, consultation.derniere(CategorieJournal.EQUIPAGE).orElseThrow(),
                "@CachePut a déposé l'entrée : la lecture ne va pas en base");
    }

    @Test
    void lAppelInterneDeLArchivisteEstAussiIntercepte() {
        // Au démarrage, archiverAllumage appelle consigner sur this. La dernière étape a été déposée en mémoire.
        journal.save(new EntreeJournal(null, Instant.now(), CategorieJournal.ALLUMAGE, "plus récente, mais hors archiviste"));

        assertTrue(consultation.derniere(CategorieJournal.ALLUMAGE).orElseThrow().message().startsWith("Sondes lancées : "));
    }

    @Test
    void laRouteDuJournalPasseParLaMemoireTampon() {
        Argument<List<EntreeJournal>> type = Argument.listOf(EntreeJournal.class);
        List<EntreeJournal> premiere = client.toBlocking().retrieve(
                vega(client, HttpRequest.GET("/archives/journal?categorie=EQUIPAGE")), type);
        journal.save(new EntreeJournal(null, Instant.now(), CategorieJournal.EQUIPAGE, "écrite en contournant l'archiviste"));

        assertEquals(premiere, client.toBlocking().retrieve(vega(client, HttpRequest.GET("/archives/journal?categorie=EQUIPAGE")), type));
    }

    @Test
    void lesCachesSontConfiguresParApplicationYml() {
        for (String nom : List.of(ConsultationJournal.RUBRIQUES, ConsultationJournal.DERNIERES)) {
            Cache<?, ?> caffeine = (Cache<?, ?>) ctx.getBean(SyncCache.class, Qualifiers.byName(nom)).getNativeCache();

            assertEquals(10, caffeine.policy().eviction().orElseThrow().getMaximum(), nom);
            assertEquals(Duration.ofMinutes(10), caffeine.policy().expireAfterWrite().orElseThrow().getExpiresAfter(), nom);
        }
    }

    @Test
    void laRubriqueEnMemoireNePeutPasEtreModifiee() {
        List<EntreeJournal> rubrique = consultation.rubrique(CategorieJournal.ALLUMAGE);

        assertFalse(rubrique.isEmpty());
        assertThrows(UnsupportedOperationException.class, rubrique::clear);
    }
}
