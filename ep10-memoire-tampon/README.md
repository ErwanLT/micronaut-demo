# Épisode 10 : la Mémoire Tampon 🧠

![Couverture — Épisode 10 : la Mémoire Tampon](cover.jpg)

> *« Consulter les archives, c'est descendre en chambre froide à chaque fois. La mémoire tampon garde sous la main
> les rubriques déjà lues, et l'archiviste la tient à jour à chaque écriture. »*

Dixième module de la Station AOT-1. On repart des archives (ép. 9) et on met en cache la lecture du journal de bord
avec **Micronaut Cache** et **Caffeine** : `@Cacheable` pour lire, `@CacheInvalidate` et `@CachePut` pour écrire.

## Concept : la mémoire tampon

| Élément de la station | Équivalent technique |
|---|---|
| La mémoire tampon | deux caches Caffeine, `journal-rubriques` et `journal-dernieres` |
| Lire une rubrique | `ConsultationJournal.rubrique`, `@Cacheable` |
| La dernière entrée d'une rubrique | `ConsultationJournal.derniere`, `@Cacheable` |
| L'archiviste qui écrit | `ArchivisteDeBord.consigner`, `@CacheInvalidate` + `@CachePut` |
| Le canal radio (port) | `micronaut.server.port: 8210` |

## Voir la mémoire tampon travailler

Comme à l'ép. 9, `mn:run` démarre PostgreSQL avec Test Resources (Docker requis) :

```bash
./mvnw -pl ep10-memoire-tampon mn:run
```

Pour voir le cache, il faut une écriture qui ne passe pas par l'archiviste. Ci-dessous, la station tourne en jar
contre un PostgreSQL jetable (voir l'ép. 9), et une ligne est insérée directement avec `psql` :

```bash
curl -H 'Content-Type: application/json' -d '{"message":"Ronde de nuit sans incident"}' http://localhost:8210/archives/journal
curl 'http://localhost:8210/archives/journal?categorie=EQUIPAGE'
```

```json
[{"id":6,"horodatage":"2026-12-15T06:47:53.104089Z","categorie":"EQUIPAGE","message":"Ronde de nuit sans incident"}]
```

```bash
docker exec archives-aot1 psql -U station -d archives -c \
  "insert into journal_de_bord (horodatage, categorie, message) values (now(), 'EQUIPAGE', 'Glissée sous la porte des archives')"
curl 'http://localhost:8210/archives/journal?categorie=EQUIPAGE'
```

```json
[{"id":6,"horodatage":"2026-12-15T06:47:53.104089Z","categorie":"EQUIPAGE","message":"Ronde de nuit sans incident"}]
```

La ligne 7 est en base, mais la rubrique vient de la mémoire tampon. Une note écrite par l'API passe par
l'archiviste, qui invalide la rubrique :

```bash
curl -H 'Content-Type: application/json' -d '{"message":"Relève de quart"}' http://localhost:8210/archives/journal
curl 'http://localhost:8210/archives/journal?categorie=EQUIPAGE'
```

```json
[{"id":8,...,"message":"Relève de quart"},{"id":7,...,"message":"Glissée sous la porte des archives"},{"id":6,...,"message":"Ronde de nuit sans incident"}]
```

Les tests (Docker requis) :

```bash
./mvnw -pl ep10-memoire-tampon -am test
```

## Les concepts, un par un

### Lire : `@Cacheable`

```java
@Singleton
public class ConsultationJournal {

    public static final String RUBRIQUES = "journal-rubriques";
    public static final String DERNIERES = "journal-dernieres";

    @Cacheable(RUBRIQUES)
    public List<EntreeJournal> rubrique(CategorieJournal categorie) {
        return List.copyOf(journal.findByCategorieOrderByHorodatageDesc(categorie));
    }

    @Cacheable(DERNIERES)
    public Optional<EntreeJournal> derniere(CategorieJournal categorie) {
        return journal.findFirstByCategorieOrderByHorodatageDesc(categorie);
    }
}
```

La clé est construite à partir des paramètres, ici la seule catégorie. Au premier appel pour `EQUIPAGE`, la méthode
s'exécute et son résultat est rangé dans le cache. Aux appels suivants, la méthode ne s'exécute plus.

`List.copyOf` : la même liste est rendue à tous les lecteurs. Une liste modifiable dans un cache, c'est une liste que
le premier lecteur venu peut vider pour tous les autres. Le test `laRubriqueEnMemoireNePeutPasEtreModifiee` le vérifie.

### Écrire : `@CacheInvalidate` et `@CachePut`

```java
@CacheInvalidate(value = ConsultationJournal.RUBRIQUES, parameters = "categorie")
@CachePut(value = ConsultationJournal.DERNIERES, parameters = "categorie")
public EntreeJournal consigner(CategorieJournal categorie, String message) {
    return journal.save(new EntreeJournal(null, Instant.now(horloge), categorie, message));
}
```

Deux stratégies, une par cache :

- la rubrique est **invalidée** : la prochaine lecture repartira de la base, et verra la nouvelle entrée ;
- la nouvelle entrée est **déposée** comme dernière de sa rubrique : la prochaine lecture de `derniere` ne va même pas
  en base. `@CachePut` range la valeur de retour, un `EntreeJournal` ; `derniere` la rend dans un `Optional`.

`parameters = "categorie"` est indispensable. `consigner` a deux paramètres. Sans cette précision, la clé serait faite
de la catégorie **et** du message, et ne correspondrait jamais à la clé de `rubrique(categorie)`. Le contrôle par
mutation le montre : sans `parameters`, `lArchivisteInvalideLaRubriqueQuIlModifie` échoue.

L'invalidation ne touche que la rubrique concernée : une écriture en `AMARRAGE` laisse `EQUIPAGE` en mémoire
(`lInvalidationNeToucheQueLaRubriqueConcernee`).

### Configurer les caches

```yaml
micronaut:
  caches:
    journal-rubriques:
      maximum-size: 10
      expire-after-write: 10m
    journal-dernieres:
      maximum-size: 10
      expire-after-write: 10m
```

Sans cette configuration, les annotations fonctionnent quand même : le cache est créé à la volée. Mais ce n'est pas un
bean nommé, et il garde les réglages par défaut. Le test `lesCachesSontConfiguresParApplicationYml` lit la politique
de Caffeine (taille maximale, expiration) dans les deux caches configurés.

L'expiration est un filet de sécurité. Une écriture qui contourne l'archiviste, comme le `psql` plus haut, reste
invisible jusqu'à ce que la rubrique expire, ou qu'une écriture de l'archiviste l'invalide.

### Une mémoire par station

Caffeine garde ses entrées dans le tas de la JVM. Deux stations qui partagent la même base ont chacune leur mémoire
tampon : une note écrite par la première n'invalide pas la rubrique de la seconde. Pour plusieurs instances, il faut
un cache partagé entre instances (Micronaut s'intègre par exemple à Hazelcast ou à Redis), ou une expiration courte.

## Sous le capot : l'appel interne est intercepté

Les annotations de cache sont des annotations d'interception (`@Around`), comme `@Derivation` à l'ép. 3 et
`@CircuitBreaker` à l'ép. 8. Le bean `ArchivisteDeBord` est donc une sous-classe générée,
`$ArchivisteDeBord$Definition$Intercepted`, qui redéfinit `consigner`.

Au démarrage, `archiverAllumage` appelle `consigner` sur `this`. Comme `this` est l'instance de la sous-classe, l'appel
passe par la méthode redéfinie, et donc par le cache. Le test `lAppelInterneDeLArchivisteEstAussiIntercepte` le
vérifie : la dernière étape d'allumage est dans `journal-dernieres` sans que personne ne l'ait lue.

Avec Spring Cache en mode proxy, le mode par défaut de Spring AOP, ce même appel interne ne passerait pas par le
proxy, et le cache serait ignoré.

## Les tests

`MemoireTamponTest` observe le cache de l'extérieur. Il écrit directement par le repository, sans passer par
l'archiviste : si la lecture suivante ne voit pas cette écriture, c'est qu'elle vient de la mémoire tampon.
`@MicronautTest(rebuildContext = true)` : chaque test commence avec des caches vides.

| Test | Ce qu'il montre |
|---|---|
| `uneRubriqueLueDeuxFoisVientDeLaMemoireTampon` | la seconde lecture ne voit pas la base |
| `lArchivisteInvalideLaRubriqueQuIlModifie` | après `consigner`, la rubrique est relue |
| `lInvalidationNeToucheQueLaRubriqueConcernee` | une écriture en `AMARRAGE` laisse `EQUIPAGE` en cache |
| `laDerniereEntreeEstDeposeeParLArchiviste` | `@CachePut` : la dernière entrée est servie sans requête |
| `lAppelInterneDeLArchivisteEstAussiIntercepte` | l'appel sur `this` passe par le cache |
| `laRouteDuJournalPasseParLaMemoireTampon` | même chose par `GET /archives/journal?categorie=EQUIPAGE` |
| `lesCachesSontConfiguresParApplicationYml` | taille et expiration appliquées à Caffeine |
| `laRubriqueEnMemoireNePeutPasEtreModifiee` | la liste en cache est non modifiable |

Contrôles par mutation, chacun annulé ensuite : sans `@CacheInvalidate`, sans `@CachePut`, sans `parameters`, sans la
configuration, ou avec une route qui lit le repository directement, au moins un test échoue.

Le test hérité `leJournalSeConsulteParCategorie` (ép. 9) écrivait par le repository : il passe maintenant par
l'archiviste, seul à tenir la mémoire tampon à jour.

## Architecture du module

```
ep10-memoire-tampon/
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── tampon/
    │   │   │   └── ConsultationJournal     (nouveau : @Cacheable)
    │   │   ├── archives/
    │   │   │   ├── ArchivisteDeBord        (+ @CacheInvalidate, @CachePut)
    │   │   │   ├── JournalDeBordRepository (+ findFirstByCategorieOrderByHorodatageDesc)
    │   │   │   └── JournalController       (lit les rubriques par la mémoire tampon)
    │   │   └── noyau/, sas/, communication/, voisinage/  (hérités)
    │   └── resources/application.yml       (port 8210, micronaut.caches)
    └── test/java/fr/eletutour/station
        └── tampon/MemoireTamponTest
```

## Et après ?

Le journal est rapide, mais n'importe qui peut encore y écrire, et n'importe qui peut amarrer un vaisseau. L'épisode
11 installe un lecteur de badge : Micronaut Security, authentification Basic, règles `@Secured` par rôle, équipage
en base avec des mots de passe en empreinte.
