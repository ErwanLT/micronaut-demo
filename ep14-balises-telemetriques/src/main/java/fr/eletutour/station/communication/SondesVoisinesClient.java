package fr.eletutour.station.communication;

import io.micronaut.http.annotation.Get;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.retry.annotation.CircuitBreaker;
import io.micronaut.retry.annotation.Recoverable;

import java.util.Optional;

/**
 * Le client des sondes voisines, derrière ses boucliers.
 * <p>
 * {@link CircuitBreaker} : en cas d'erreur, l'appel est retenté ; si les tentatives échouent toutes, le disjoncteur
 * s'ouvre et les appels suivants échouent aussitôt, sans solliciter la sonde, jusqu'au réarmement. Dans tous les cas
 * d'échec, le repli ({@link DernierContactConnu}) prend le relais.
 * <p>
 * {@link Recoverable} active la recherche du repli : sans lui, l'exception remonte et le {@code @Fallback} est ignoré.
 */
@Client(id = "sondes-voisines")
@Recoverable
public interface SondesVoisinesClient {

    /** Un 404 de la sonde devient un Optional vide : ce n'est pas une panne, rien n'est retenté. */
    @Get("/voisinage/sondes/{indicatif}/releve")
    @CircuitBreaker(attempts = "${station.baie.bouclier.tentatives:2}",
            delay = "${station.baie.bouclier.delai:200ms}",
            reset = "${station.baie.bouclier.rearmement:10s}")
    Optional<Releve> releve(String indicatif);
}
