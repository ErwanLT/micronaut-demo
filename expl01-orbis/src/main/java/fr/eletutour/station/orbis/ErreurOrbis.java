package fr.eletutour.station.orbis;

import graphql.ErrorClassification;

/**
 * Les refus de la bibliothèque. graphql-java range la classification dans {@code extensions.classification} :
 * le client lit un code stable plutôt que de deviner à partir du message.
 */
public enum ErreurOrbis implements ErrorClassification {
    CIVILISATION_INCONNUE,
    TITRE_VIDE
}
