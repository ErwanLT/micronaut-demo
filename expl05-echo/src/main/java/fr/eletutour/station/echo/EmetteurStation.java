package fr.eletutour.station.echo;

import io.micronaut.configuration.kafka.annotation.KafkaClient;
import io.micronaut.configuration.kafka.annotation.KafkaKey;
import io.micronaut.configuration.kafka.annotation.Topic;

/**
 * L'émetteur de la station : une interface, dont Micronaut Kafka génère le producteur à la compilation, comme
 * le client HTTP déclaratif de l'ép. 7.
 * <p>
 * La clé est l'émetteur : Kafka range toutes les transmissions d'un même émetteur dans la même partition, et les
 * livre donc dans l'ordre où elles ont été envoyées.
 */
@KafkaClient(id = "station")
public interface EmetteurStation {

    /** Rend la main quand Kafka a accusé réception, sans attendre qu'Écho ait traité le message. */
    @Topic("transmissions")
    void transmettre(@KafkaKey String emetteur, Transmission transmission);
}
