package fr.eletutour.station.rubra;

import io.micronaut.configuration.picocli.MicronautFactory;
import io.micronaut.context.ApplicationContext;
import io.micronaut.context.env.Environment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Les commandes de Rubra, exécutées comme en ligne de commande, mais avec la sortie capturée.
 * Chaque test démarre son propre contexte : la position du rover ne fuit pas d'un test à l'autre.
 */
class CommandesRubraTest {

    private ApplicationContext contexte;
    private final StringWriter sortie = new StringWriter();
    private final StringWriter erreurs = new StringWriter();

    @BeforeEach
    void demarrer() {
        contexte = ApplicationContext.run(Environment.CLI, Environment.TEST);
    }

    @AfterEach
    void arreter() {
        contexte.close();
    }

    private int rubra(String... arguments) {
        return new CommandLine(Rubra.class, new MicronautFactory(contexte))
                .setOut(new PrintWriter(sortie, true))
                .setErr(new PrintWriter(erreurs, true))
                .execute(arguments);
    }

    @Test
    void leRoverSuitSesOrdres() {
        int code = rubra("piloter", "--depart", "0,0", "--cap", "N", "AADA");

        assertEquals(0, code, erreurs.toString());
        assertTrue(sortie.toString().contains("Rover en (1,2), cap E"), sortie.toString());
    }

    @Test
    void leRoverSArreteDevantUnRocher() {
        // Le rocher de la carte par défaut est en (2,2).
        int code = rubra("piloter", "--depart", "2,0", "--cap", "N", "AAAA");

        assertEquals(CodesDeSortie.OBSTACLE, code);
        assertTrue(sortie.toString().contains("rocher en (2,2), arrêt en (2,1)"), sortie.toString());
    }

    @Test
    void leRoverNeSortPasDeLaCarte() {
        int code = rubra("piloter", "--depart", "0,0", "--cap", "O", "A");

        assertEquals(CodesDeSortie.OBSTACLE, code);
        assertTrue(sortie.toString().contains("bord de la carte en (-1,0), arrêt en (0,0)"), sortie.toString());
    }

    @Test
    void unOrdreInconnuEstRefuseAvantLeDepart() {
        int code = rubra("piloter", "AXA");

        assertEquals(CommandLine.ExitCode.USAGE, code);
        assertTrue(erreurs.toString().contains("ordre inconnu « X » : A, R, G ou D"), erreurs.toString());
        assertEquals("", sortie.toString(), "le rover n'a pas bougé");
    }

    @Test
    void unDepartMalEcritEstRefuse() {
        int code = rubra("piloter", "--depart", "2;3", "A");

        assertEquals(CommandLine.ExitCode.USAGE, code);
        assertTrue(erreurs.toString().contains("position « 2;3 » : attendu x,y"), erreurs.toString());
    }

    @Test
    void unDepartSurUnRocherEstRefuse() {
        int code = rubra("piloter", "--depart", "2,2", "A");

        assertEquals(CommandLine.ExitCode.USAGE, code);
        assertTrue(erreurs.toString().contains("départ impossible en (2,2) : rocher"), erreurs.toString());
    }

    @Test
    void laCarteVientDeLaConfiguration() {
        int code = rubra("carte");

        assertEquals(0, code);
        String[] lignes = sortie.toString().strip().split("\\R");
        assertEquals(5, lignes.length, sortie.toString());
        // y croît vers le haut : la dernière ligne affichée est y = 0, avec la base B en (0,0).
        assertEquals("B....", lignes[4]);
        assertEquals("..#..", lignes[2]);
    }

    @Test
    void chaqueSousCommandeASonAide() {
        int code = rubra("piloter", "--help");

        assertEquals(0, code, erreurs.toString());
        assertTrue(sortie.toString().contains("Usage: rubra piloter"), sortie.toString());
    }

    @Test
    void laCommandeSansSousCommandeAfficheLAide() {
        int code = rubra();

        assertEquals(CommandLine.ExitCode.USAGE, code);
        assertTrue(erreurs.toString().contains("Usage: rubra"), erreurs.toString());
    }
}
