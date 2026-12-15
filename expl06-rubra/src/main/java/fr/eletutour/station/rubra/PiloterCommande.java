package fr.eletutour.station.rubra;

import picocli.CommandLine;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

import java.io.PrintWriter;
import java.util.Set;
import java.util.concurrent.Callable;

/**
 * Exécute une suite d'ordres. Le rover s'arrête avant un rocher ou le bord de la carte, et la commande rend
 * alors {@link CodesDeSortie#OBSTACLE}.
 */
@Command(name = "piloter", mixinStandardHelpOptions = true, description = "Exécute une suite d'ordres : A avance, R recule, G et D tournent.")
class PiloterCommande implements Callable<Integer> {

    private final CarteDeRubra carte;

    @Spec
    CommandSpec spec;

    @Option(names = "--depart", converter = Position.Convertisseur.class, defaultValue = "0,0",
            description = "Case de départ, x,y (défaut : ${DEFAULT-VALUE}).")
    Position depart;

    @Option(names = "--cap", defaultValue = "N", description = "Cap de départ : ${COMPLETION-CANDIDATES}.")
    Cap cap;

    @Parameters(paramLabel = "ORDRES", converter = Ordres.Convertisseur.class, description = "Par exemple AADA.")
    Ordres ordres;

    @Inject
    PiloterCommande(CarteDeRubra carte) {
        this.carte = carte;
    }

    @Override
    public Integer call() {
        Set<Position> rochers = carte.positionsDesRochers();
        if (rochers.contains(depart) || !carte.contient(depart)) {
            throw new CommandLine.ParameterException(spec.commandLine(), "départ impossible en " + depart + " : "
                    + (rochers.contains(depart) ? "rocher" : "hors de la carte"));
        }
        PrintWriter sortie = spec.commandLine().getOut();
        Position ici = depart;
        Cap face = cap;
        for (char ordre : ordres.lettres()) {
            switch (ordre) {
                case 'G' -> face = face.gauche();
                case 'D' -> face = face.droite();
                default -> {
                    int sens = ordre == 'A' ? 1 : -1;
                    Position suivante = ici.plus(sens * face.dx, sens * face.dy);
                    if (!carte.contient(suivante) || rochers.contains(suivante)) {
                        String obstacle = carte.contient(suivante) ? "rocher" : "bord de la carte";
                        sortie.println(obstacle + " en " + suivante + ", arrêt en " + ici + ", cap " + face);
                        return CodesDeSortie.OBSTACLE;
                    }
                    ici = suivante;
                }
            }
        }
        sortie.println("Rover en " + ici + ", cap " + face);
        return CommandLine.ExitCode.OK;
    }
}
