package fr.eletutour.station.rubra;

import picocli.CommandLine;

/** Une case de la carte. x croît vers l'est, y vers le nord. */
public record Position(int x, int y) {

    /** Lit {@code x,y}, tel qu'on l'écrit sur la ligne de commande ou dans la configuration. */
    public static Position lire(String texte) {
        String[] parties = texte.strip().split(",");
        try {
            if (parties.length == 2) {
                return new Position(Integer.parseInt(parties[0].strip()), Integer.parseInt(parties[1].strip()));
            }
        } catch (NumberFormatException e) {
            // Même message que pour un séparateur manquant.
        }
        throw new CommandLine.TypeConversionException("position « " + texte + " » : attendu x,y");
    }

    Position plus(int dx, int dy) {
        return new Position(x + dx, y + dy);
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }

    /** Branche {@link #lire(String)} sur Picocli pour {@code --depart}. */
    static class Convertisseur implements CommandLine.ITypeConverter<Position> {
        @Override
        public Position convert(String valeur) {
            return lire(valeur);
        }
    }
}
