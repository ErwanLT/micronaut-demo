package fr.eletutour.station.noyau.tableaudebord;

import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Property;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;

/**
 * Déclare le {@link BadgeDeMission} uniquement quand l'environnement {@code mission} est actif.
 * <p>
 * Le nom vient d'une propriété dédiée à cet environnement ({@code mission.nom}), injectée avec
 * {@code @Property}. L'absence de cette propriété ne pose pas de problème hors de l'environnement
 * {@code mission}, puisque la factory entière est conditionnée.
 */
@Factory
@Requires(env = "mission")
public class BadgeDeMissionFactory {

    @Singleton
    BadgeDeMission badgeDeMission(@Property(name = "mission.nom") String nom) {
        return new BadgeDeMission(nom);
    }
}
