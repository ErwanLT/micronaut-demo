package fr.eletutour.station.communication.erreur;

import io.micronaut.http.HttpStatus;

import java.net.URI;

/**
 * Un refus de la baie de communication : le relevé demandé ne peut pas être fourni.
 * <p>
 * Même principe que les refus du sas (ép. 5) : chaque refus porte son type de problème, son titre et son statut,
 * et {@link RefusBaieHandler} les traduit en {@code application/problem+json}.
 */
public abstract sealed class RefusBaie extends RuntimeException permits SondeInconnueException, SondesInjoignablesException {

    private static final String PROBLEMES = "https://station-aot1.example/problemes/";

    private final String indicatif;

    protected RefusBaie(String indicatif, String raison) {
        super(raison);
        this.indicatif = indicatif;
    }

    public String indicatif() {
        return indicatif;
    }

    protected abstract String code();

    public abstract String titre();

    public abstract HttpStatus statut();

    public URI type() {
        return URI.create(PROBLEMES + code());
    }
}
