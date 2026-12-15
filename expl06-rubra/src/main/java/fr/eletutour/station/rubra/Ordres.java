package fr.eletutour.station.rubra;

import picocli.CommandLine;

import java.util.List;

/**
 * Une suite d'ordres, écrite d'un bloc : {@code AADA}. A avance, R recule, G et D tournent sur place.
 * Une lettre inconnue est refusée à la conversion, avant que le rover ne bouge.
 */
public record Ordres(List<Character> lettres) {

    static class Convertisseur implements CommandLine.ITypeConverter<Ordres> {
        @Override
        public Ordres convert(String valeur) {
            List<Character> lettres = valeur.toUpperCase().chars().mapToObj(c -> (char) c).toList();
            for (char lettre : lettres) {
                if ("ARGD".indexOf(lettre) < 0) {
                    throw new CommandLine.TypeConversionException("ordre inconnu « " + lettre + " » : A, R, G ou D");
                }
            }
            return new Ordres(lettres);
        }
    }
}
