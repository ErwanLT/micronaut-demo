package fr.eletutour.station.sas.service;

import io.micronaut.http.HttpStatus;

/**
 * Un départ est demandé pour un vaisseau qui n'est pas à quai.
 */
public final class VaisseauAbsentException extends RefusSas {

    public VaisseauAbsentException(String immatriculation) {
        super(immatriculation, "aucun vaisseau " + immatriculation + " à quai");
    }

    @Override
    protected String code() {
        return "vaisseau-absent";
    }

    @Override
    public String titre() {
        return "Vaisseau absent";
    }

    @Override
    public HttpStatus statut() {
        return HttpStatus.NOT_FOUND;
    }
}
