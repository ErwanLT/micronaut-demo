package fr.eletutour.station.noyau;

import fr.eletutour.station.rubra.Rubra;
import io.micronaut.configuration.picocli.PicocliRunner;

/**
 * Point d'entrée de Rubra : une ligne de commande.
 * <p>
 * {@code PicocliRunner} démarre le contexte Micronaut (environnement {@code cli}), exécute la commande, ferme le
 * contexte et rend le code de sortie, transmis tel quel au système.
 */
public class Application {

    public static void main(String[] args) {
        System.exit(PicocliRunner.execute(Rubra.class, args));
    }
}
