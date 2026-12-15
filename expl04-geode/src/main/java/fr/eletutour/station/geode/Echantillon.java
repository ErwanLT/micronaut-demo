package fr.eletutour.station.geode;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.data.annotation.Relation;
import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;
import java.util.List;

/**
 * Un échantillon de Géode : un document de la collection {@code echantillons}, avec son site et ses mesures
 * rangés dedans.
 * <p>
 * L'identifiant est un {@code ObjectId} généré par MongoDB ; Micronaut Data le présente ici comme sa chaîne
 * hexadécimale.
 */
@MappedEntity("echantillons")
@Serdeable
public record Echantillon(
        @Id @GeneratedValue @Nullable String id,
        String code,
        TypeEchantillon type,
        Instant preleveLe,
        @Relation(Relation.Kind.EMBEDDED) Site site,
        List<Mesure> mesures) {
}
