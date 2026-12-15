package fr.eletutour.station.echo;

/** Une transmission illisible : la relire ne la rendra pas lisible. */
public class TransmissionBrouilleeException extends RuntimeException {

    public TransmissionBrouilleeException(Transmission transmission) {
        super("transmission " + transmission.id() + " de " + transmission.emetteur() + " brouillée");
    }
}
