# Exploration 4 : Géode, la planète aux échantillons 🪨

![Couverture — Exploration 4 : Géode, la planète aux échantillons](cover.jpg)

> *« Une roche a une densité, une glace une salinité, un gaz une pression. Le carnet de Géode range tout dans la
> même collection, et chaque échantillon garde ses propres mesures. »*

Quatrième exploration de la Station AOT-1. Elle part du sas d'amarrage (**ép. 4**) et range des prélèvements dans
**MongoDB** avec **Micronaut Data MongoDB** : documents, sous-documents, requêtes dérivées écrites à la compilation,
une requête `$elemMatch` écrite à la main, un index unique, et **Test Resources** pour un vrai MongoDB pendant les
tests.

## Concept : le carnet de prélèvements

| Élément de Géode | Équivalent technique |
|---|---|
| Un échantillon | `Echantillon`, un record `@MappedEntity("echantillons")` |
| Le site du prélèvement | `Site`, un `@Embeddable` rangé dans le document |
| Les mesures | `List<Mesure>` : chaque échantillon porte les siennes |
| Le carnet | `CarnetDePrelevements`, une interface `@MongoRepository` |
| La règle « un code, un échantillon » | `IndexDuCarnet` : index unique posé au démarrage |
| Le guichet | `EchantillonsController` sur `/geode/echantillons` |
| Le canal radio (port) | `micronaut.server.port: 8304` |

Dépendances ajoutées : `micronaut-data-mongodb`, `mongodb-driver-sync`, `micronaut-test-resources-client`, et le
processeur `micronaut-data-document-processor`.

## Lancer l'exploration

Docker doit tourner : Test Resources démarre MongoDB.

```bash
./mvnw -pl expl04-geode mn:run
```

```bash
curl -s -H 'Content-Type: application/json' -d '{
  "code": "R-001", "type": "ROCHE", "preleveLe": "2026-12-01T08:00:00Z",
  "site": {"secteur": "Cratère Nord", "profondeurMetres": 12},
  "mesures": [{"grandeur": "densite", "valeur": 3.4, "unite": "g/cm³"},
              {"grandeur": "durete", "valeur": 7, "unite": "Mohs"}]}' \
  localhost:8304/geode/echantillons
```

Requêtes disponibles : `GET /geode/echantillons/{id}`, `?type=GAZ`, `?secteur=Cratère%20Nord`,
`/seuil?grandeur=densite&min=3`.

### L'image MongoDB de Test Resources

L'image choisie par défaut par Test Resources 4.3.1, `mongo:8.3.8`, refuse de démarrer sur un noyau Linux 6.19 ou
plus récent, ce qui est le cas de Docker Desktop ici (`7.0.14-linuxkit`) :

```
MongoDB cannot start: Linux kernel versions 6.19 and newer has a known incompatibility with this version of
MongoDB. See https://jira.mongodb.org/browse/SERVER-121912 for more information.
```

Le symptôme côté test est moins clair : `Test resources service wasn't able to resolve expression 'mongodb.uri':
request timed out`, au bout de 60 secondes. L'image est fixée dans `application.yml` :

```yaml
test-resources:
  containers:
    mongodb:
      image-name: mongo:8.2.12
```

## Les concepts, un par un

### Un document, pas des tables

Un échantillon est un seul document. Le site et les mesures sont rangés dedans, pas dans des collections à part.
L'identifiant est un `ObjectId` généré par MongoDB, présenté en Java comme sa chaîne hexadécimale.

Les échantillons ne se ressemblent pas : une glace a une température et une salinité, un gaz une seule pression.
Chacun porte la liste de ses mesures, sans colonne vide pour celles des autres.

### Des requêtes écrites à la compilation

Comme Micronaut Data JDBC à l'ép. 9, le processeur lit le nom des méthodes et écrit la requête à la compilation,
cette fois en filtre MongoDB. Ce qui part réellement vers la base (logger `io.micronaut.data.query`) :

| Méthode | Requête MongoDB |
|---|---|
| `findByTypeOrderByPreleveLeDesc(GAZ)` | `aggregate [{"$match": {"type": {"$eq": "GAZ"}}}, {"$sort": {"preleveLe": -1}}]` |
| `findBySiteSecteur("Faille…")` | `find {"site.secteur": {"$eq": "Faille…"}}` |
| `findById(...)` | `find {"_id": {"$eq": {"$oid": "6b211d9f…"}}}` |

Pour descendre dans `site.secteur`, Micronaut Data doit savoir que `site` est un objet rangé dans le document :
`Site` est `@Embeddable` et la propriété `@Relation(EMBEDDED)`. Sans cela, la compilation échoue :
`Cannot query entity [Echantillon] on non-existent property: SiteSecteur`.

### `$elemMatch`

« Les échantillons dont la densité dépasse 3 » ne s'écrit pas en notation pointée :

```
{'mesures.grandeur': 'densite', 'mesures.valeur': {$gte: 3}}
```

Ce filtre accepte une roche de densité 1,1 et de dureté 8 : une mesure s'appelle `densite`, une **autre** vaut au
moins 3. `$elemMatch` applique les deux conditions au même élément de la liste :

```java
@MongoFindQuery(filter = "{mesures: {$elemMatch: {grandeur: :grandeur, valeur: {$gte: :seuil}}}}")
List<Echantillon> auDessusDe(String grandeur, double seuil);
```

### Un index unique, posé par l'application

MongoDB n'a pas de schéma, et Micronaut Data MongoDB sait créer les collections (option
`micronaut.data.mongodb.create-collections`), pas les index. `IndexDuCarnet` pose un index unique sur `code`
au démarrage (`createIndex` ne fait rien s'il existe déjà). Un code en double donne une erreur `E11000` du pilote,
que Micronaut Data enveloppe dans une `DataAccessException` ; le contrôleur la transforme en **409**.

## Les tests

`CarnetDePrelevementsTest` (8 tests) passe par HTTP et lit aussi le document brut avec le `MongoClient` :
relecture, structure du document (`ObjectId`, sous-document `site`, liste `mesures`), échantillons de formes
différentes, requêtes dérivées par type et par secteur, seuil `$elemMatch`, code en double (409), identifiant
inconnu (404).

Vérifié par mutation : avec le filtre en notation pointée, le test du seuil échoue. Avec les 27 tests hérités de
l'ép. 4, 35 au total.

Géode n'a pas été essayé en image native.

## Architecture du module

```
expl04-geode/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/geode/
    │   │   ├── Echantillon, Site, Mesure, TypeEchantillon
    │   │   ├── CarnetDePrelevements        (@MongoRepository)
    │   │   ├── IndexDuCarnet               (index unique sur code)
    │   │   └── EchantillonsController
    │   └── resources/application.yml       (port 8304, image MongoDB de Test Resources)
    └── test/java/fr/eletutour/station/geode/CarnetDePrelevementsTest
```

Le reste du module est la station de l'ép. 4, inchangée, sur le port 8304.
