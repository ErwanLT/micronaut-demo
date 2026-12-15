package fr.eletutour.station.horloge;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.serde.annotation.Serdeable;

/**
 * L'état de l'horloge de mission : combien de rondes, et la dernière (absente avant la première).
 */
@Serdeable
public record EtatHorloge(int rondes, @Nullable Ronde derniereRonde) {
}
