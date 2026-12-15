# Épisode 9 : les Archives Cryogéniques 🧊

![Couverture — Épisode 9 : les Archives Cryogéniques](cover.jpg)

> *« Jusqu'ici, la station oubliait tout à chaque redémarrage. Les archives cryogéniques gardent le journal de bord
> au froid : la séquence d'allumage, chaque arrivée et chaque départ au sas, et les notes de l'équipage. »*

Neuvième module de la Station AOT-1. On repart des boucliers (ép. 8) et on donne une mémoire durable à la station :
une base **PostgreSQL**, un repository **Micronaut Data JDBC** dont le SQL est écrit à la compilation, un schéma
versionné par **Flyway**, et **Test Resources** pour avoir une vraie base pendant les tests, sans rien installer.

## Concept : les archives

| Élément de la station | Équivalent technique |
|---|---|
| Une ligne du journal | `EntreeJournal`, un record `@MappedEntity` |
| Le registre des archives | `JournalDeBordRepository`, une interface `@JdbcRepository` |
| L'archiviste | `ArchivisteDeBord`, qui consigne l'allumage et les mouvements du sas |
| La salle des registres | `JournalController`, sur `/archives/journal` |
| Le plan des chambres froides | `db/migration/V1__journal_de_bord.sql`, appliqué par Flyway |
| La base de test | Test Resources : un conteneur `postgres:18.6` démarré dans Docker |
| Le canal radio (port) | `micronaut.server.port: 8209` |

## Lancer la station

Docker doit tourner. `mn:run` démarre PostgreSQL dans un conteneur, et fournit son URL à la station :

```bash
./mvnw -pl ep09-archives-cryogeniques mn:run
```

```
INFO  o.f.c.FlywayExecutor - Database: jdbc:postgresql://localhost:63020/test?loggerLevel=OFF (PostgreSQL 18.6)
INFO  i.m.r.Micronaut - Startup completed in 4008ms. Server Running: http://localhost:8209
```

Le journal contient déjà la séquence d'allumage. Un amarrage et un départ s'y ajoutent :

```bash
curl 'http://localhost:8209/archives/journal?categorie=ALLUMAGE'
curl -X DELETE http://localhost:8209/sas/amarrages/VEG-1042   # après un amarrage, voir l'ép. 5
curl 'http://localhost:8209/archives/journal?categorie=AMARRAGE'
```

```json
[{"id":7,"horodatage":"2026-12-15T06:41:19.535194Z","categorie":"AMARRAGE","message":"VEG-1042 a quitté le quai 1"},{"id":6,"horodatage":"2026-12-15T06:41:19.496604Z","categorie":"AMARRAGE","message":"VEG-1042 (Cargo Vega) amarré au quai 1"}]
```

L'équipage peut écrire une note. Une note vide est refusée par la validation de l'ép. 5 :

```bash
curl -H 'Content-Type: application/json' -d '{"message":"Ronde de nuit sans incident"}' http://localhost:8209/archives/journal
curl -i -H 'Content-Type: application/json' -d '{"message":" "}' http://localhost:8209/archives/journal
```

```
HTTP/1.1 400 Bad Request

{"type":"https://zalando.github.io/problem/constraint-violation","title":"Constraint Violation","status":400,"violations":[{"field":"ecrire.note.message","message":"must not be blank"}]}
```

### Par le jar

Test Resources ne sert qu'au développement : le jar ne contient pas son client. Il attend une vraie base, passée par
variables d'environnement. Par exemple avec un PostgreSQL jetable :

```bash
docker run -d --rm --name archives-aot1 -e POSTGRES_USER=station -e POSTGRES_PASSWORD=station \
  -e POSTGRES_DB=archives -p 55432:5432 postgres:18.6
./mvnw -pl ep09-archives-cryogeniques -am package -DskipTests
DATASOURCES_DEFAULT_URL=jdbc:postgresql://localhost:55432/archives \
DATASOURCES_DEFAULT_USERNAME=station DATASOURCES_DEFAULT_PASSWORD=station \
  java -jar ep09-archives-cryogeniques/target/ep09-archives-cryogeniques-1.0-SNAPSHOT.jar
```

Au premier démarrage, Flyway crée le schéma :

```
INFO  o.f.c.i.s.JdbcTableSchemaHistory - Creating Schema History table "public"."flyway_schema_history" ...
INFO  o.f.c.i.c.DbMigrate - Migrating schema "public" to version "1 - journal de bord"
INFO  o.f.c.i.c.DbMigrate - Successfully applied 1 migration to schema "public", now at version v1 (execution time 00:00.008s)
```

Au suivant, il n'a rien à faire, et le journal reprend où il s'était arrêté :

```
INFO  o.f.c.i.c.DbMigrate - Schema "public" is up to date. No migration necessary.
```

Les tests (Docker requis) :

```bash
./mvnw -pl ep09-archives-cryogeniques -am test
```

## Les concepts, un par un

### L'entité : un record

```java
@MappedEntity("journal_de_bord")
@Serdeable
public record EntreeJournal(
        @Id @GeneratedValue @Nullable Long id,
        Instant horodatage,
        CategorieJournal categorie,
        String message) { }
```

`@MappedEntity` relie le record à la table. `@GeneratedValue` laisse la base attribuer l'identifiant (`BIGSERIAL`) :
il vaut `null` avant l'enregistrement, et `save` renvoie une copie avec l'identifiant rempli. L'énumération
`CategorieJournal` est stockée sous forme de texte.

### Le repository : du SQL écrit à la compilation

```java
@JdbcRepository(dialect = Dialect.POSTGRES)
public interface JournalDeBordRepository extends CrudRepository<EntreeJournal, Long> {

    List<EntreeJournal> findByCategorieOrderByHorodatageDesc(CategorieJournal categorie);

    List<EntreeJournal> findTop20OrderByHorodatageDesc();
}
```

Aucune implémentation à écrire. Le processeur `micronaut-data-processor` lit le nom de chaque méthode, le traduit en
requête, et range le SQL dans les métadonnées générées (`$JournalDeBordRepository$Intercepted$Definition$Exec`). Pour
le voir :

```bash
python3 -c "
import glob,re
for f in glob.glob('ep09-archives-cryogeniques/target/classes/fr/eletutour/station/archives/*Repository*.class'):
    for m in sorted(set(re.findall(rb'(?:SELECT|INSERT)[ -~]+', open(f,'rb').read()))): print(m.decode())
"
```

Extrait de la sortie :

```
INSERT INTO "journal_de_bord" ("horodatage","categorie","message") VALUES (?,?,?)
SELECT entree_journal_."id",entree_journal_."horodatage",entree_journal_."categorie",entree_journal_."message" FROM "journal_de_bord" entree_journal_ ORDER BY entree_journal_."horodatage" DESC LIMIT 20
SELECT entree_journal_."id",entree_journal_."horodatage",entree_journal_."categorie",entree_journal_."message" FROM "journal_de_bord" entree_journal_ WHERE (entree_journal_."categorie" = ?) ORDER BY entree_journal_."horodatage" DESC
...
```

Une faute dans un nom de méthode (`findByCategory`, propriété inexistante) est une erreur de **compilation**, pas une
surprise au démarrage. Le test `leSqlEstEcritALaCompilation` lit la requête dans les métadonnées de la méthode,
sans l'exécuter.

Micronaut Data JDBC n'est pas JPA : pas de session, pas de chargement paresseux, pas de cache de premier niveau. Une
méthode, une requête.

### Flyway : le schéma versionné

`src/main/resources/db/migration/V1__journal_de_bord.sql` crée la table et un index. Flyway applique au démarrage
les migrations qui manquent, et note chacune dans `flyway_schema_history`. Pour faire évoluer le schéma, on ajoute
un `V2__...sql`, on ne modifie jamais un fichier déjà appliqué.

```yaml
flyway:
  datasources:
    default:
      enabled: true
```

### Test Resources : une vraie base, sans configuration

`application.yml` déclare le type de base, mais pas d'URL :

```yaml
datasources:
  default:
    db-type: postgres
    dialect: POSTGRES
    driver-class-name: org.postgresql.Driver
```

Au lancement des tests ou de `mn:run`, le plugin Maven démarre un petit service Test Resources. Quand la station
cherche `datasources.default.url` sans la trouver, le client Test Resources demande la valeur à ce service. Le
service démarre alors un conteneur `postgres:18.6` avec Testcontainers, et répond avec son URL, son utilisateur et
son mot de passe.

Deux réglages dans le `pom.xml` :

```xml
<micronaut.test.resources.enabled>true</micronaut.test.resources.enabled>

<dependency>
    <groupId>io.micronaut.testresources</groupId>
    <artifactId>micronaut-test-resources-client</artifactId>
    <scope>provided</scope>
</dependency>
```

Le client a dû être ajouté à la main : sans lui, la station démarrait en
`No URL specified` alors que le service, lui, avait bien chargé son fournisseur PostgreSQL. En portée `test`, les
tests passaient mais `mn:run` échouait de la même façon. La portée `provided` le met dans les deux classpaths, et le
laisse hors du jar.

### L'archiviste

```java
@EventListener
void archiverAllumage(ServerStartupEvent event) {
    sequence.etapes().forEach(etape -> consigner(CategorieJournal.ALLUMAGE, etape));
}
```

`ServerStartupEvent` arrive après le `StartupEvent` qu'écoute la séquence d'allumage (ép. 1) : les cinq étapes sont
déjà là. `RegistreAmarrage` consigne chaque arrivée et chaque départ. Chaque entrée est horodatée par l'horloge de
bord (`Clock`, ép. 1).

Les quais restent en mémoire : seul le journal est archivé.

### Une base, c'est bloquant

JDBC attend la réponse de la base. Comme le client HTTP de l'ép. 7, ce travail ne doit pas occuper la boucle
d'événements de Netty : `JournalController` et `AmarrageController`, qui écrit dans le journal à chaque amarrage,
passent en `@ExecuteOn(TaskExecutors.BLOCKING)`.

## Les tests

`ArchivesCryogeniquesTest` tourne contre le PostgreSQL de Test Resources. Les tests hérités aussi : tout le module
démarre la station, donc la base. Un seul conteneur sert toute la suite.

| Test | Ce qu'il montre |
|---|---|
| `leRepositoryEnregistreEtRelit` | `save` attribue l'identifiant, `findById` relit |
| `laSequenceDAllumageEstArchivee` | les étapes d'allumage sont en base au démarrage |
| `unAmarrageEtUnDepartSontArchives` | `POST` puis `DELETE` au sas : deux entrées, la plus récente en tête |
| `leJournalSeConsulteParCategorie` | `GET /archives/journal?categorie=EQUIPAGE` |
| `lEquipagePeutEcrireDansLeJournal` | `POST /archives/journal`, puis relecture en base |
| `uneNoteVideEstRefusee` | 400 de validation |
| `leSqlEstEcritALaCompilation` | la requête dérivée est dans les métadonnées générées |

La base est partagée par toute la suite : chaque test pose ses propres repères (une immatriculation tirée au hasard,
un message unique) au lieu de compter les lignes de la table. `@MicronautTest(transactional = false)` désactive la
transaction que Micronaut Test ouvre (et annule) autour de chaque test : ici, les écritures passent par HTTP, sur
d'autres threads, hors de cette transaction.

Contrôle par mutation : sans la ligne qui archive le départ, `unAmarrageEtUnDepartSontArchives` échoue
(`but was: <[ARC-6922 (Cargo Vega) amarré au quai 1]>`).

## Architecture du module

```
ep09-archives-cryogeniques/
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── archives/                   (nouveau)
    │   │   │   ├── EntreeJournal           (@MappedEntity)
    │   │   │   ├── CategorieJournal
    │   │   │   ├── JournalDeBordRepository (@JdbcRepository)
    │   │   │   ├── ArchivisteDeBord        (consigne allumage et mouvements)
    │   │   │   ├── NoteEquipage            (@NotBlank)
    │   │   │   └── JournalController       (/archives/journal)
    │   │   ├── sas/                        (RegistreAmarrage archive, AmarrageController bloquant)
    │   │   └── noyau/, communication/, voisinage/  (hérités)
    │   └── resources/
    │       ├── application.yml             (port 8209, datasources, flyway)
    │       └── db/migration/V1__journal_de_bord.sql
    └── test/java/fr/eletutour/station
        └── archives/ArchivesCryogeniquesTest
```

## Et après ?

Chaque lecture du journal interroge la base. L'épisode 10 installe une mémoire tampon : Micronaut Cache et Caffeine,
avec `@Cacheable`, `@CachePut` et `@CacheInvalidate`.
