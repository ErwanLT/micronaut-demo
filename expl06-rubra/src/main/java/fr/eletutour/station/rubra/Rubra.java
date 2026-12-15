package fr.eletutour.station.rubra;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/** La commande racine. Seule, elle ne fait rien : elle rappelle ses sous-commandes. */
@Command(name = "rubra", mixinStandardHelpOptions = true, version = "Rubra 1.0",
        description = "Pilote le rover de Rubra, la planète rouge.",
        subcommands = {PiloterCommande.class, CarteCommande.class})
public class Rubra implements Runnable {

    @Spec
    CommandSpec spec;

    @Override
    public void run() {
        throw new CommandLine.ParameterException(spec.commandLine(), "indiquez une sous-commande : piloter ou carte");
    }
}
