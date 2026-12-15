package fr.eletutour.station.sas.service;

import io.micronaut.http.HttpStatus;

import java.net.URI;

/**
 * Un refus du sas : la demande est bien formée, mais la station ne peut pas y donner suite.
 * <p>
 * Chaque refus dit lui-même son type de problème, son titre et son statut HTTP. Un seul gestionnaire d'erreurs
 * ({@code RefusSasHandler}) les traduit tous en {@code application/problem+json}, avec le message en {@code detail}.
 */
public abstract sealed class RefusSas extends RuntimeException permits AmarrageRefuseException, VaisseauAbsentException {

    private static final String PROBLEMES = "https://station-aot1.example/problemes/";

    private final String immatriculation;

    protected RefusSas(String immatriculation, String raison) {
        super(raison);
        this.immatriculation = immatriculation;
    }

    public String immatriculation() {
        return immatriculation;
    }

    /** Le dernier segment de l'URI du type de problème, par exemple {@code amarrage-refuse}. */
    protected abstract String code();

    public abstract String titre();

    public abstract HttpStatus statut();

    public URI type() {
        return URI.create(PROBLEMES + code());
    }
}
