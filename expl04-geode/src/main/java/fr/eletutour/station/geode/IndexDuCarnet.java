package fr.eletutour.station.geode;

import com.mongodb.client.MongoClient;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.micronaut.context.event.StartupEvent;
import io.micronaut.runtime.event.annotation.EventListener;
import jakarta.inject.Singleton;

/**
 * Le code d'un échantillon est unique. MongoDB n'a pas de schéma, et Micronaut Data MongoDB sait créer les
 * collections, pas les index : c'est l'application qui le pose au démarrage. {@code createIndex} ne fait rien si l'index existe déjà.
 */
@Singleton
class IndexDuCarnet {

    private final MongoClient mongo;

    IndexDuCarnet(MongoClient mongo) {
        this.mongo = mongo;
    }

    @EventListener
    void poser(StartupEvent demarrage) {
        mongo.getDatabase("geode").getCollection("echantillons")
                .createIndex(Indexes.ascending("code"), new IndexOptions().unique(true).name("code_unique"));
    }
}
