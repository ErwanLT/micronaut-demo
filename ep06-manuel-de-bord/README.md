# Épisode 6 : le Manuel de Bord 📘

![Couverture — Épisode 6 : le Manuel de Bord](cover.jpg)

> *« Un sas qui refuse des demandes doit expliquer comment les écrire. Le manuel se rédige en même temps que la
> station, pas après coup. »*

Sixième module de la Station AOT-1. On repart de la quarantaine (ép. 5) et on écrit le **manuel de bord** : une
spécification OpenAPI produite **pendant la compilation** par le processeur `micronaut-openapi`, servie par la station
avec une page Swagger UI. Les réponses d'erreur `problem+json` y sont documentées.

## Concept : le manuel

| Élément de la station | Équivalent technique |
|---|---|
| Le manuel de bord | `META-INF/swagger/station-aot-1-1.0.yml`, écrit dans `target/classes` à la compilation |
| La page de garde | `@OpenAPIDefinition` sur `Application` |
| Les chapitres | `@Tag` sur les contrôleurs, `@Operation` sur les méthodes |
| Les avis de refus | `@ApiResponse` avec `application/problem+json` et un `@Schema` |
| La salle de lecture | Swagger UI, généré lui aussi, servi sur `/swagger-ui/index.html` |
| Le canal radio (port) | `micronaut.server.port: 8206` |

## Lancer la station

```bash
./mvnw -pl ep06-manuel-de-bord mn:run
```

Puis ouvrir <http://localhost:8206/swagger-ui/index.html>, ou lire la spécification brute :

```bash
curl http://localhost:8206/swagger/station-aot-1-1.0.yml
```

Par le jar, et les tests :

```bash
./mvnw -pl ep06-manuel-de-bord -am package -DskipTests
java -jar ep06-manuel-de-bord/target/ep06-manuel-de-bord-1.0-SNAPSHOT.jar
./mvnw -pl ep06-manuel-de-bord -am test
```

## Les concepts, un par un

### Le processeur et ses réglages

Deux ajouts au `pom.xml` : les annotations (Swagger) et le processeur qui écrit la spécification.

```xml
<dependency>
    <groupId>io.micronaut.openapi</groupId>
    <artifactId>micronaut-openapi-annotations</artifactId>
    <scope>compile</scope>
</dependency>
```

```xml
<path>
    <groupId>io.micronaut.openapi</groupId>
    <artifactId>micronaut-openapi</artifactId>
    <version>${micronaut.openapi.version}</version>
</path>
```

Le processeur lit un fichier `openapi.properties` à la racine du module :

```properties
micronaut.openapi.views.spec=swagger-ui.enabled=true
```

Cette ligne lui fait générer, en plus de la spécification, la page Swagger UI et ses ressources
(`META-INF/swagger/views/swagger-ui/`). Il n'y a pas de dépendance Swagger UI à l'exécution : les fichiers sont
copiés dans le jar pendant la compilation.

### La page de garde

```java
@OpenAPIDefinition(info = @Info(
        title = "Station AOT-1",
        version = "1.0",
        description = "Le sas d'amarrage de la Station AOT-1 : état de la station et quarantaine des vaisseaux."))
public class Application { ... }
```

Le titre et la version donnent le nom du fichier : `station-aot-1-1.0.yml`. Sans cette annotation, le processeur
écrit un `service-1.0.0.yml` générique.

### Les routes et les erreurs documentées

```java
@Post
@Status(HttpStatus.CREATED)
@Operation(summary = "Demander un quai",
        description = "Le vaisseau obtient le premier quai libre si sa demande passe la quarantaine.")
@ApiResponse(responseCode = "201", description = "Vaisseau amarré",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = Amarrage.class)))
@ApiResponse(responseCode = "400", description = "Demande refusée par la quarantaine",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemeValidation.class)))
@ApiResponse(responseCode = "409", description = "Vaisseau déjà à quai, ou plus de quai libre",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemeAmarrage.class)))
public Amarrage amarrer(@Body @Valid DemandeAmarrage demande) { ... }
```

Le 409 est décrit par `ProblemeAmarrage`, le record déjà renvoyé par notre `RefusSasHandler` (ép. 5) : le manuel et
la réponse partagent la même classe. Le 404 du départ (`DELETE /sas/amarrages/{immatriculation}`) est documenté de la
même façon. Le 400, lui, est écrit par `micronaut-problem-json`. `ProblemeValidation` est un
record qui ne sert qu'à le décrire, avec sa liste de `violations`.

### Ce que le processeur trouve tout seul

Sans annotation supplémentaire, la spécification reprend :

- les routes, méthodes HTTP et paramètres de chemin des contrôleurs ;
- les records `@Serdeable`, avec les types (`LocalDate` devient `format: date`, `Instant` `format: date-time`) ;
- **les contraintes de validation** de l'épisode 5 : `pattern`, `minLength`, `maxLength`, `minimum`, `maximum`, et
  même le message personnalisé, en extension `x-pattern-message` ;
- l'énumération `NiveauAlerte`, avec ses trois valeurs ;
- **la Javadoc** des classes, recopiée dans les `description`.

Ce dernier point a une contrepartie : la Javadoc d'un DTO parle souvent de sa mécanique interne
(`$EtatStation$Introspection`…). Pour que le manuel public reste lisible, chaque DTO porte une
`@Schema(description = ...)`, qui remplace la Javadoc dans la spécification.

### Servir le manuel

La spécification et la page sont dans le classpath. Deux routes statiques les exposent :

```yaml
micronaut:
  router:
    static-resources:
      swagger:
        paths: classpath:META-INF/swagger
        mapping: /swagger/**
      swagger-ui:
        paths: classpath:META-INF/swagger/views/swagger-ui
        mapping: /swagger-ui/**
```

## Sous le capot

Tout est écrit pendant `compile` :

```bash
./mvnw -pl ep06-manuel-de-bord compile
ls ep06-manuel-de-bord/target/classes/META-INF/swagger ep06-manuel-de-bord/target/classes/META-INF/swagger/views/swagger-ui
```

```
ep06-manuel-de-bord/target/classes/META-INF/swagger:
station-aot-1-1.0.yml
views

ep06-manuel-de-bord/target/classes/META-INF/swagger/views/swagger-ui:
index.html
res
```

À l'exécution, la station ne construit rien : elle sert des fichiers. Avec springdoc, côté Spring, la spécification
est construite à l'exécution, en inspectant les contrôleurs, à la première demande de `/v3/api-docs`. Le prix est ailleurs : les ressources de Swagger UI pèsent un peu moins de 2 Mo
dans le jar.

## Les tests

`ManuelDeBordTest` relit la spécification **dans le classpath**, avec SnakeYAML, puis par HTTP :

- la page de garde et les trois routes ;
- les contraintes de `DemandeAmarrage` traduites en `pattern`, `minimum`, `maximum`, `maxLength` et `required` ;
- les réponses 201, 400 et 409 de `POST /sas/amarrages`, avec leurs schémas ;
- les champs de `ProblemeAmarrage` et de `ProblemeValidation` ;
- la spécification et Swagger UI servis par la station ;
- la description publique de `DemandeAmarrage`, et non sa Javadoc ;
- **le manuel ne ment pas** : le test provoque un vrai 400 et compare ses champs à ceux que `ProblemeValidation`
  annonce. Si `micronaut-problem-json` changeait de format, ce test le dirait.

## Architecture du module

```
ep06-manuel-de-bord/
├── openapi.properties              (réglages du processeur : Swagger UI)
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── Application.java     (+ @OpenAPIDefinition)
    │   │   ├── noyau/               (hérité, inchangé)
    │   │   └── sas/
    │   │       ├── controller/      (+ @Tag, @Operation, @ApiResponse)
    │   │       ├── service/
    │   │       ├── dto/             (+ @Schema(description))
    │   │       ├── quarantaine/
    │   │       └── erreur/          ProblemeAmarrage, ProblemeValidation (nouveau, documentation seule)
    │   └── resources/
    │       └── application.yml      (port 8206, routes statiques /swagger et /swagger-ui)
    └── test/java/fr/eletutour/station
        └── manuel/                  ManuelDeBordTest
```

## Et après ?

L'épisode 7 ouvre la baie de communication : la station interroge les sondes voisines avec un client HTTP
déclaratif, dont l'implémentation est elle aussi générée à la compilation.
