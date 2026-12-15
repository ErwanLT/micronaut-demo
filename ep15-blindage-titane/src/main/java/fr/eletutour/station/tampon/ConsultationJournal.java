package fr.eletutour.station.tampon;

import fr.eletutour.station.archives.CategorieJournal;
import fr.eletutour.station.archives.EntreeJournal;
import fr.eletutour.station.archives.JournalDeBordRepository;
import io.micronaut.cache.annotation.Cacheable;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;

/**
 * La lecture du journal, à travers la mémoire tampon.
 * <p>
 * Les deux lectures sont mises en cache, la clé étant la catégorie. C'est l'archiviste qui tient ces caches à jour
 * quand il écrit : il invalide la rubrique et dépose la nouvelle dernière entrée.
 */
@Singleton
public class ConsultationJournal {

    /** Une rubrique entière, la plus récente en premier. */
    public static final String RUBRIQUES = "journal-rubriques";
    /** La dernière entrée de chaque rubrique. */
    public static final String DERNIERES = "journal-dernieres";

    private final JournalDeBordRepository journal;

    public ConsultationJournal(JournalDeBordRepository journal) {
        this.journal = journal;
    }

    @Cacheable(RUBRIQUES)
    public List<EntreeJournal> rubrique(CategorieJournal categorie) {
        // Copie non modifiable : la même liste sera rendue à tous les lecteurs suivants.
        return List.copyOf(journal.findByCategorieOrderByHorodatageDesc(categorie));
    }

    @Cacheable(DERNIERES)
    public Optional<EntreeJournal> derniere(CategorieJournal categorie) {
        return journal.findFirstByCategorieOrderByHorodatageDesc(categorie);
    }
}
