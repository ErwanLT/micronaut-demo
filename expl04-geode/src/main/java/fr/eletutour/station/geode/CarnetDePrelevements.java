package fr.eletutour.station.geode;

import io.micronaut.data.mongodb.annotation.MongoFindQuery;
import io.micronaut.data.mongodb.annotation.MongoRepository;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;

/**
 * Le carnet de prélèvements. Comme avec Micronaut Data JDBC (ép. 9), les requêtes sont écrites à la compilation
 * à partir du nom des méthodes ; elles sont simplement écrites en filtres MongoDB plutôt qu'en SQL.
 */
@MongoRepository(databaseName = "geode")
public interface CarnetDePrelevements extends CrudRepository<Echantillon, String> {

    List<Echantillon> findByTypeOrderByPreleveLeDesc(TypeEchantillon type);

    /** {@code site.secteur} : la requête dérivée descend dans le sous-document. */
    List<Echantillon> findBySiteSecteur(String secteur);

    /**
     * Les échantillons dont <em>une même</em> mesure porte la grandeur demandée et dépasse le seuil.
     * {@code $elemMatch} applique les deux conditions au même élément de la liste.
     */
    @MongoFindQuery(filter = "{mesures: {$elemMatch: {grandeur: :grandeur, valeur: {$gte: :seuil}}}}")
    List<Echantillon> auDessusDe(String grandeur, double seuil);
}
