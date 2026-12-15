package fr.eletutour.station.rubra;

/**
 * Les codes de sortie de Rubra, pour les scripts qui l'appellent. 0 et 2 sont ceux de Picocli
 * ({@code ExitCode.OK}, {@code ExitCode.USAGE}) ; 3 est propre à Rubra.
 */
public final class CodesDeSortie {

    /** Le rover a rencontré un rocher ou le bord de la carte et s'est arrêté avant. */
    public static final int OBSTACLE = 3;

    private CodesDeSortie() {
    }
}
