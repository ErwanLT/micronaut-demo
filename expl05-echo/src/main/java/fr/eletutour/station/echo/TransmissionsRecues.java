package fr.eletutour.station.echo;

import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.time.Instant;
import java.util.UUID;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface TransmissionsRecues extends CrudRepository<TransmissionRecue, UUID> {

    /**
     * Archive une transmission, sauf si elle l'est déjà. Kafka garantit « au moins une fois » : une transmission
     * peut arriver deux fois, et la seconde ne doit rien changer.
     *
     * @return 1 si la transmission est nouvelle, 0 si elle était déjà archivée
     */
    @Query("""
            INSERT INTO transmission_recue (id, emetteur, contenu, emise_le, recue_le)
            VALUES (:id, :emetteur, :contenu, :emiseLe, :recueLe)
            ON CONFLICT (id) DO NOTHING""")
    int archiver(UUID id, String emetteur, String contenu, Instant emiseLe, Instant recueLe);

    long countById(UUID id);
}
