package fr.eletutour.station.archives;

import fr.eletutour.station.noyau.SequenceAllumage;
import fr.eletutour.station.tampon.ConsultationJournal;
import io.micronaut.cache.annotation.CacheInvalidate;
import io.micronaut.cache.annotation.CachePut;
import io.micronaut.runtime.event.annotation.EventListener;
import io.micronaut.runtime.server.event.ServerStartupEvent;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Instant;

/**
 * L'archiviste : consigne dans les archives ce qui se passe à bord.
 */
@Singleton
public class ArchivisteDeBord {

    private final JournalDeBordRepository journal;
    private final SequenceAllumage sequence;
    private final Clock horloge;

    public ArchivisteDeBord(JournalDeBordRepository journal, SequenceAllumage sequence, Clock horloge) {
        this.journal = journal;
        this.sequence = sequence;
        this.horloge = horloge;
    }

    /**
     * Archive une entrée, horodatée par l'horloge de bord (ép. 1), et tient la mémoire tampon à jour : la rubrique
     * en cache est invalidée, la nouvelle entrée devient la dernière connue. La clé des deux caches est la
     * catégorie, d'où {@code parameters = "categorie"} : le message ne fait pas partie de la clé.
     */
    @CacheInvalidate(value = ConsultationJournal.RUBRIQUES, parameters = "categorie")
    @CachePut(value = ConsultationJournal.DERNIERES, parameters = "categorie")
    public EntreeJournal consigner(CategorieJournal categorie, String message) {
        return journal.save(new EntreeJournal(null, Instant.now(horloge), categorie, message));
    }

    /**
     * Le serveur a démarré : la séquence d'allumage (ép. 1) est terminée, on archive ses étapes.
     * {@code ServerStartupEvent} arrive après le {@code StartupEvent} qu'écoute la séquence.
     */
    @EventListener
    void archiverAllumage(ServerStartupEvent event) {
        sequence.etapes().forEach(etape -> consigner(CategorieJournal.ALLUMAGE, etape));
    }
}
