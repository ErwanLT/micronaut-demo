package fr.eletutour.station.badge;

import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

/**
 * Le registre de l'équipage, en base (migration {@code V2__equipage.sql}).
 */
@JdbcRepository(dialect = Dialect.POSTGRES)
public interface RegistreEquipage extends CrudRepository<MembreEquipage, String> {
}
