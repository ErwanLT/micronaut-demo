package fr.eletutour.station.tempestas;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/**
 * Un bulletin de la vigie météo de Tempestas.
 *
 * @param numero  croissant, sert d'identifiant SSE : c'est lui que le client renvoie dans {@code Last-Event-ID}
 * @param ventKmh la vitesse du vent mesurée
 * @param alerte  CALME, COUP DE VENT ou TEMPÊTE
 */
@Serdeable
public record Bulletin(long numero, int ventKmh, String alerte, Instant emisLe) {

    static String alertePour(int ventKmh) {
        if (ventKmh >= 200) {
            return "TEMPÊTE";
        }
        return ventKmh >= 100 ? "COUP DE VENT" : "CALME";
    }
}
