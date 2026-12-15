package fr.eletutour.station.communication.erreur;

import io.micronaut.http.HttpStatus;

/**
 * Le disjoncteur est ouvert et le repli n'a aucun relevé en mémoire pour cette sonde.
 * <p>
 * La sonde existe peut-être très bien : c'est la liaison qui manque. D'où un 503, et non un 404.
 */
public final class SondesInjoignablesException extends RefusBaie {

    public SondesInjoignablesException(String indicatif) {
        super(indicatif, "sonde " + indicatif + " injoignable, aucun relevé en mémoire");
    }

    @Override
    protected String code() {
        return "sondes-injoignables";
    }

    @Override
    public String titre() {
        return "Sondes injoignables";
    }

    @Override
    public HttpStatus statut() {
        return HttpStatus.SERVICE_UNAVAILABLE;
    }
}
