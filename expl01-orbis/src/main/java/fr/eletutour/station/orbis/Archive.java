package fr.eletutour.station.orbis;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

/**
 * Une archive de la bibliothèque. Elle ne porte que l'identifiant de sa civilisation : c'est GraphQL qui ira
 * chercher la civilisation, seulement si le client la demande.
 */
@MappedEntity("archive")
public record Archive(@Id @GeneratedValue @Nullable Long id, String titre, int ere, Long civilisationId) {
}
