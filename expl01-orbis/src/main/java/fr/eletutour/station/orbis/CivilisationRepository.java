package fr.eletutour.station.orbis;

import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.Collection;
import java.util.List;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface CivilisationRepository extends CrudRepository<Civilisation, Long> {

    /** Toutes les civilisations d'un lot, en une seule requête {@code WHERE id IN (...)}. */
    List<Civilisation> findByIdIn(Collection<Long> ids);

    List<Civilisation> findAllOrderByNom();
}
