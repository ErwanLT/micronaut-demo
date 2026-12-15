package fr.eletutour.station.ferrum;

import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

/** Un filon de la mine : ce qu'il contenait, et ce qui en est déjà sorti. */
@MappedEntity("filon")
public record Filon(@Id @GeneratedValue Long id, String nom, String minerai, int reserveTonnes, int extraitTonnes) {

    int resteTonnes() {
        return reserveTonnes - extraitTonnes;
    }
}
