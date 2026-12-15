package fr.eletutour.station.communication.erreur;

import io.micronaut.http.HttpStatus;

/**
 * Aucune sonde voisine ne répond à cet indicatif.
 */
public final class SondeInconnueException extends RefusBaie {

    public SondeInconnueException(String indicatif) {
        super(indicatif, "aucune sonde " + indicatif + " en orbite");
    }

    @Override
    protected String code() {
        return "sonde-inconnue";
    }

    @Override
    public String titre() {
        return "Sonde inconnue";
    }

    @Override
    public HttpStatus statut() {
        return HttpStatus.NOT_FOUND;
    }
}
