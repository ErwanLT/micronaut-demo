package fr.eletutour.station.archives;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.serde.annotation.Serdeable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Une ligne du journal de bord, archivée dans la table {@code journal_de_bord}.
 * <p>
 * Un record suffit : Micronaut Data lit sa structure dans l'introspection générée, pas par réflexion.
 */
@MappedEntity("journal_de_bord")
@Serdeable
@Schema(description = "Entrée du journal de bord.")
public record EntreeJournal(
        @Id @GeneratedValue @Nullable Long id,
        Instant horodatage,
        CategorieJournal categorie,
        String message) {

    /** Une entrée pas encore archivée : la base lui donnera son identifiant. */
    public static EntreeJournal nouvelle(CategorieJournal categorie, String message) {
        return new EntreeJournal(null, Instant.now(), categorie, message);
    }
}
