package fr.eletutour.station.sas.service;

import io.micronaut.http.HttpStatus;

/**
 * Le vaisseau est en règle, mais la station ne peut pas l'accueillir : déjà amarré, ou plus de quai libre.
 */
public final class AmarrageRefuseException extends RefusSas {

    public AmarrageRefuseException(String immatriculation, String raison) {
        super(immatriculation, raison);
    }

    @Override
    protected String code() {
        return "amarrage-refuse";
    }

    @Override
    public String titre() {
        return "Amarrage refusé";
    }

    @Override
    public HttpStatus statut() {
        return HttpStatus.CONFLICT;
    }
}
