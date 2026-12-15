package fr.eletutour.station.communication;

import io.micronaut.http.annotation.Get;
import io.micronaut.http.client.annotation.Client;

import java.util.Optional;

/**
 * Le client des sondes voisines : une interface, rien de plus.
 * <p>
 * L'implémentation est générée à la compilation. L'adresse vient de la configuration
 * ({@code micronaut.http.services.sondes-voisines.url}).
 */
@Client(id = "sondes-voisines")
public interface SondesVoisinesClient {

    /** Un 404 de la sonde devient un Optional vide. */
    @Get("/voisinage/sondes/{indicatif}/releve")
    Optional<Releve> releve(String indicatif);
}
