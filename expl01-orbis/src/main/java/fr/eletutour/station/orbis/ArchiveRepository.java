package fr.eletutour.station.orbis;

import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.Collection;
import java.util.List;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface ArchiveRepository extends CrudRepository<Archive, Long> {

    List<Archive> findByEreOrderByTitre(int ere);

    List<Archive> findAllOrderByTitre();

    /** Les archives de plusieurs civilisations, en une seule requête. */
    List<Archive> findByCivilisationIdInOrderByTitre(Collection<Long> civilisationIds);
}
