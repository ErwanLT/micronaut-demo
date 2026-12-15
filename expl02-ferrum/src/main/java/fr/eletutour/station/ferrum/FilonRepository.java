package fr.eletutour.station.ferrum;

import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface FilonRepository extends CrudRepository<Filon, Long> {

    List<Filon> findAllOrderById();

    /**
     * Retire des tonnes d'un filon, seulement s'il en reste assez. La vérification et la mise à jour tiennent dans
     * une seule requête : deux mineurs qui valident en même temps ne peuvent pas vider le filon deux fois.
     *
     * @return 1 si l'extraction est enregistrée, 0 sinon
     */
    @Query("""
            UPDATE filon SET extrait_tonnes = extrait_tonnes + :tonnes
            WHERE id = :id AND extrait_tonnes + :tonnes <= reserve_tonnes""")
    int extraire(long id, int tonnes);
}
