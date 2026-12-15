package fr.eletutour.station.oracula;

/** Le modèle a demandé un outil avec des arguments hors des règles. */
public class DemandeOutilRefuseeException extends RuntimeException {

    public DemandeOutilRefuseeException(String message) {
        super(message);
    }
}
