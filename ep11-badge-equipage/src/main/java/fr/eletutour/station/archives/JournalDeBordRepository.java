package fr.eletutour.station.archives;

import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

/**
 * Le registre des archives. Aucune implémentation à écrire : Micronaut Data la génère à la compilation, et
 * traduit le nom de chaque méthode en requête SQL pour PostgreSQL.
 */
@JdbcRepository(dialect = Dialect.POSTGRES)
public interface JournalDeBordRepository extends CrudRepository<EntreeJournal, Long> {

    List<EntreeJournal> findByCategorieOrderByHorodatageDesc(CategorieJournal categorie);

    List<EntreeJournal> findTop20OrderByHorodatageDesc();

    Optional<EntreeJournal> findFirstByCategorieOrderByHorodatageDesc(CategorieJournal categorie);
}
