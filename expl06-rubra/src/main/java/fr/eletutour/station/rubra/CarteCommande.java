package fr.eletutour.station.rubra;

import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

import java.util.Set;

/** Affiche la carte, nord en haut : B pour la base en (0,0), # pour un rocher. */
@Command(name = "carte", mixinStandardHelpOptions = true, description = "Affiche la carte du secteur.")
class CarteCommande implements Runnable {

    private final CarteDeRubra carte;

    @Spec
    CommandSpec spec;

    @Inject
    CarteCommande(CarteDeRubra carte) {
        this.carte = carte;
    }

    @Override
    public void run() {
        Set<Position> rochers = carte.positionsDesRochers();
        for (int y = carte.hauteur() - 1; y >= 0; y--) {
            StringBuilder ligne = new StringBuilder();
            for (int x = 0; x < carte.largeur(); x++) {
                Position ici = new Position(x, y);
                ligne.append(rochers.contains(ici) ? '#' : x == 0 && y == 0 ? 'B' : '.');
            }
            spec.commandLine().getOut().println(ligne);
        }
    }
}
