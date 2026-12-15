# Exploration 1 : Orbis, la planète-bibliothèque 📚

![Couverture — Exploration 1 : Orbis, la planète-bibliothèque](cover.jpg)

> *« Orbis ne répond pas aux questions qu'on ne lui pose pas. Ses archivistes livrent exactement ce qu'on leur
> demande : le titre, ou le titre et la civilisation qui l'a écrit, jamais plus. »*

Première exploration de la Station AOT-1. Elle part des archives cryogéniques (**ép. 9**) et n'y revient pas : la
station garde son API REST, Orbis ajoute à côté un catalogue **GraphQL** avec **Micronaut GraphQL** (au-dessus de
graphql-java), branché sur la même base PostgreSQL. Au programme : schéma, requêtes, mutation, erreurs typées et
résolution du **N+1** par lot avec des DataLoaders.

## Concept : la bibliothèque

| Élément d'Orbis | Équivalent technique |
|---|---|
| Le catalogue | `src/main/resources/schema.graphqls` |
| Une archive, une civilisation | `Archive` et `Civilisation`, deux records `@MappedEntity` |
| Le bibliothécaire | `Bibliothecaire` : les résolveurs (data fetchers) |
| Le guichet | `CatalogueGraphQL` : le bean `GraphQL` servi sur `/graphql` |
| Les chariots de lecture | `LotsDeLecture` : un `DataLoaderRegistry` neuf par requête (`@RequestScope`) |
| Les refus | `ErreurOrbis` : `CIVILISATION_INCONNUE`, `TITRE_VIDE` |
| Les rayonnages | `db/migration/V2__bibliotheque_orbis.sql` : 3 civilisations, 6 archives |
| Le canal radio (port) | `micronaut.server.port: 8301` |

## Lancer l'exploration

Comme à l'ép. 9, Docker doit tourner : Test Resources démarre PostgreSQL.

```bash
./mvnw -pl expl01-orbis mn:run
```

L'explorateur GraphiQL est sur http://localhost:8301/graphiql. En ligne de commande :

```bash
curl -s -H 'Content-Type: application/json' \
  -d '{"query":"{ archives(ere: 3) { titre civilisation { nom } } }"}' \
  localhost:8301/graphql
```

```json
{"data":{"archives":[
  {"titre":"Carte des vents solaires","civilisation":{"nom":"Les Cartographes"}},
  {"titre":"Codex des Marées","civilisation":{"nom":"Les Tisserands"}},
  {"titre":"Hymne au silicium","civilisation":{"nom":"Le Chœur de Silice"}}]}}
```

Le client choisit ses champs : `{ archives(ere: 3) { titre } }` ne renvoie que les titres, et ne charge aucune
civilisation.

## Les concepts, un par un

### Le schéma d'abord

Le contrat est écrit à la main dans `schema.graphqls`, puis relié aux résolveurs dans `CatalogueGraphQL` avec un
`RuntimeWiring`. Micronaut GraphQL expose ensuite tout bean `GraphQL` sur `/graphql` (POST et GET). Seuls les
champs qui demandent un calcul ont un résolveur. Les autres (`titre`, `nom`...) sont lus par le résolveur par défaut,
que Micronaut GraphQL remplace (`MicronautBeanPropertyDataFetcher`) : il lit l'introspection générée à la
compilation (les records `@MappedEntity` en ont une) et ne retombe sur le `PropertyDataFetcher` de graphql-java,
qui utilise la réflexion, que pour un type sans introspection.

### Le N+1, et les DataLoaders

`Archive` ne porte que `civilisationId`. Si le résolveur de `Archive.civilisation` appelle la base, une requête qui
demande 6 archives avec leur civilisation fait 7 requêtes SQL : une pour les archives, une par archive.

Avec un `DataLoader`, le résolveur ne charge rien : il note l'identifiant. Quand graphql-java a fini le niveau
courant, le DataLoader fait un seul appel pour tout le lot :

```sql
SELECT ... FROM "archive" archive_ ORDER BY archive_."titre" ASC
SELECT ... FROM "civilisation" civilisation_ WHERE (civilisation_."id" IN (?,?,?))
```

Deux requêtes, quel que soit le nombre d'archives. Même chose dans l'autre sens pour `Civilisation.archives`.
Micronaut GraphQL lit le `DataLoaderRegistry` dans le contexte à chaque requête HTTP ; il est déclaré
`@RequestScope` pour qu'aucun cache ne survive à la requête qui l'a rempli.

### La boucle d'événements, encore

Micronaut GraphQL exécute la requête sur la boucle d'événements de Netty. Rien ne l'empêche d'y lancer du JDBC, et
rien ne le signale : la première version d'Orbis interrogeait PostgreSQL depuis `default-eventLoopGroup-2-2`.
L'ép. 7 avait montré que Micronaut refuse un client HTTP bloquant sur cette boucle ; pour JDBC, il ne voit rien.

Chaque accès à la base part donc sur le pool `blocking` (`TaskExecutors.BLOCKING`), avec un `CompletableFuture`
que graphql-java sait attendre. Les DataLoaders font de même.

### Les erreurs

GraphQL répond **200** même quand il refuse : l'erreur est dans le corps, à côté des données.

```json
{"errors":[{"message":"aucune civilisation 999 dans les archives d'Orbis",
  "locations":[{"line":1,"column":12}],"path":["deposerArchive"],
  "extensions":{"classification":"CIVILISATION_INCONNUE"}}],
 "data":{"deposerArchive":null}}
```

La mutation renvoie un `DataFetcherResult` avec une erreur dont la classification est un enum maison
(`ErreurOrbis`) : le client lit un code stable plutôt que de deviner à partir du message. Un identifiant illisible
(`"abc"`) donne la même erreur, au lieu de la `DataFetchingException` générique que produirait un
`Long.parseLong` non protégé.

Un champ inconnu est refusé avant toute exécution (`ValidationError`), sans requête SQL.

## Les tests

`OrbisGraphQLTest` (10 tests) interroge `/graphql` contre PostgreSQL. Les requêtes SQL sont comptées en écoutant le
logger `io.micronaut.data.query` : deux requêtes pour une liste d'archives avec leurs civilisations, aucune pour une
requête invalide, et aucune exécutée depuis un fil `eventLoop`.

Vérifié par mutation : en remplaçant le DataLoader par un `findById` direct, le test du N+1 échoue avec une requête
par archive. Les 67 tests hérités de l'ép. 9 passent aussi, 77 au total.

Orbis n'a pas été essayé en image native.

## Architecture du module

```
expl01-orbis/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/orbis/
    │   │   ├── Archive, Civilisation          (records @MappedEntity)
    │   │   ├── ArchiveRepository, CivilisationRepository
    │   │   ├── Bibliothecaire                 (résolveurs, pool blocking)
    │   │   ├── CatalogueGraphQL               (bean GraphQL : schéma + câblage)
    │   │   ├── LotsDeLecture                  (DataLoaderRegistry @RequestScope)
    │   │   └── ErreurOrbis                    (classifications d'erreur)
    │   └── resources/
    │       ├── schema.graphqls
    │       └── db/migration/V2__bibliotheque_orbis.sql
    └── test/java/fr/eletutour/station/orbis/OrbisGraphQLTest
```

Le reste du module est la station de l'ép. 9, inchangée, sur le port 8301.
