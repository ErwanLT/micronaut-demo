package fr.eletutour.station.rubra;

import io.micronaut.context.annotation.ConfigurationProperties;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** La carte du secteur, lue dans {@code rubra.carte} : ses dimensions et ses rochers, écrits {@code x,y}. */
@ConfigurationProperties("rubra.carte")
public record CarteDeRubra(int largeur, int hauteur, List<String> rochers) {

    Set<Position> positionsDesRochers() {
        return rochers.stream().map(Position::lire).collect(Collectors.toSet());
    }

    boolean contient(Position position) {
        return position.x() >= 0 && position.x() < largeur && position.y() >= 0 && position.y() < hauteur;
    }
}
