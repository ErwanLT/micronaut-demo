package fr.eletutour.station.noyau.exploration;

import io.micronaut.context.annotation.Prototype;

import java.util.UUID;

/**
 * Une sonde d'exploration. {@code @Prototype} : chaque injection lance une nouvelle sonde.
 */
@Prototype
public class Sonde {

    private final UUID identifiant = UUID.randomUUID();

    public UUID identifiant() {
        return identifiant;
    }
}
