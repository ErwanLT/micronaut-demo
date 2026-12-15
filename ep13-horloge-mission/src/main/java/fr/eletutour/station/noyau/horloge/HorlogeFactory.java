package fr.eletutour.station.noyau.horloge;

import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;

import java.time.Clock;

/**
 * {@link Clock} est une classe du JDK : impossible d'y poser {@code @Singleton}.
 * Une {@code @Factory} déclare le bean à sa place, et le processeur d'annotations génère aussi sa définition.
 */
@Factory
public class HorlogeFactory {

    /** L'horloge de bord, en temps universel : une seule pour toute la station. */
    @Singleton
    Clock horlogeStation() {
        return Clock.systemUTC();
    }
}
