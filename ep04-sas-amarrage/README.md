# Épisode 4 : le Sas d'Amarrage 🚪

![Couverture — Épisode 4 : le Sas d'Amarrage](cover.jpg)

> *« Une station isolée ne sert à rien. Il faut un sas : on laisse entrer les demandes, on renvoie des données,
> sans jamais ouvrir la coque. »*

Quatrième module de la Station AOT-1. On repart des circuits de dérivation (ép. 3) et on ouvre le **sas d'amarrage** :
un contrôleur HTTP qui expose l'état de la station, sérialisé en JSON **sans réflexion** grâce à Micronaut Serde.

## Concept : le sas

| Élément de la station | Équivalent technique |
|---|---|
| Le sas d'amarrage (controller) | `@Controller("/station")`, couche HTTP seule |
| La salle des opérations (service) | `StationService`, assemble l'état métier |
| La fiche d'état transmise (DTO) | Le record `EtatStation` annoté `@Serdeable` |
| Le traducteur embarqué en usine | Les classes `$Serde*` / `$Introspection` générées à la compilation |
| Le canal radio (port) | `micronaut.server.port: 8204` |

## Lancer la station

Depuis la racine du projet :

```bash
./mvnw -pl ep04-sas-amarrage mn:run
```

Contrairement aux épisodes 1 à 3, le processus ne s'arrête plus de lui-même : c'est un serveur, et il attend les
requêtes. Ctrl+C l'arrête proprement (« Support de vie en veille » s'affiche). On peut aussi passer par le jar :

```bash
./mvnw -pl ep04-sas-amarrage -am package -DskipTests
java -jar ep04-sas-amarrage/target/ep04-sas-amarrage-1.0-SNAPSHOT.jar
```

Puis interroger le sas :

```bash
curl http://localhost:8204/station/etat
```

```json
{"nom":"AOT-1","secteur":"Orbite basse terrestre","niveauAlerte":"VERT","supportVieActif":true,"sourcePrincipale":"Réacteur à fusion","puissanceKw":5000,"sourceSecours":"Panneaux solaires","sondesLancees":["f862569e-0836-47ea-b946-124d6802148a","2e2e4c91-50de-4e10-923d-2b7c1bb83570"]}
```

Les identifiants des sondes sont ceux affichés à l'étape [5] des logs de démarrage. Avec
`MICRONAUT_ENVIRONMENTS=mission`, la réponse passe en alerte `ORANGE` avec trois sondes.

Chaque requête passe aussi par les circuits de dérivation de l'épisode 3 : les appels à `nom()` et `puissanceKw()`
des sources d'énergie apparaissent dans les logs à chaque `curl`.

Les tests :

```bash
./mvnw -pl ep04-sas-amarrage -am test
```

`src/test/resources/application-test.yml` met `micronaut.server.port` à `-1` (un port libre au hasard) :
sans lui, `@MicronautTest` démarrerait son serveur sur 8204 et échouerait si la station tourne déjà
(« Port *:8204 already in use »).

## Les concepts, un par un

### Le contrôleur (couche HTTP)

Le contrôleur ne fait que déléguer au service : pas de logique métier ici.

```java
@Controller("/station")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @Get("/etat")
    public EtatStation etat() {
        return stationService.etat();
    }
}
```

### Le service (couche métier)

Le service assemble le DTO à partir des beans du noyau (sources d'énergie, support de vie, séquence d'allumage).
C'est lui qui portera la logique ; le contrôleur reste mince. (Le repository viendra plus tard, quand il y aura
de la persistance.)

```java
@Singleton
public class StationService {
    public EtatStation etat() {
        return new EtatStation(sequence.station().nom(), ...);
    }
}
```

### `@Serdeable` : JSON sans réflexion

La différence clé avec la stack Jackson classique : au lieu d'inspecter les classes au runtime (réflexion,
introspection des getters/setters), Micronaut Serde génère le code de (dé)sérialisation **à la compilation**.

```java
@Serdeable
public record EtatStation(String nom,
                          String secteur,
                          NiveauAlerte niveauAlerte,
                          boolean supportVieActif,
                          String sourcePrincipale,
                          int puissanceKw,
                          String sourceSecours,
                          List<String> sondesLancees) {
}
```

L'annotation suffit : le processeur `micronaut-serde-processor` (ajouté au `maven-compiler-plugin`) produit les
codecs. Le module déclare aussi `micronaut-serde-jackson` pour lire et écrire le JSON. Malgré son nom, il n'embarque
pas Jackson Databind : côté Jackson, `dependency:tree` montre seulement `jackson-core` (le parseur en flux, en
version 3, via `micronaut-jackson-core`) et `jackson-annotations` (pour pouvoir écrire `@JsonProperty` & co).

```bash
./mvnw -pl ep04-sas-amarrage dependency:tree | grep -i jackson
```

### Ce qui change dans le noyau

Deux retouches seulement :

- `SequenceAllumage` garde la liste des sondes lancées et l'expose par `sondesLancees()`, pour que le service
  puisse la renvoyer ;
- `Application` quitte le package `noyau` et appelle simplement `Micronaut.run(...)`. Aux épisodes précédents, elle
  fermait le contexte elle-même ; ici, le serveur Netty garde le processus en vie jusqu'à l'arrêt.

## Sous le capot

Après compilation, on voit les artefacts générés pour le DTO :

```bash
ls ep04-sas-amarrage/target/classes/fr/eletutour/station/sas/dto/
```

On y trouve `$EtatStation$Introspection`, `SerdeEtatStationSerializer` / `...Deserializer` et leurs
`$Definition` : le JSON est produit par du code généré, pas par réflexion. Pour la compilation native (ép. 15),
la sérialisation de ce DTO n'a donc besoin d'aucune configuration réflexive. Cela ne suffit pas à rendre toute
l'application compatible : une bibliothèque qui fait sa propre réflexion demandera toujours sa configuration.

Le test `DefinitionsGenereesTest` vérifie la présence de cette introspection et des beans Serde.

## Architecture du module

```
ep04-sas-amarrage/
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── Application.java        (Micronaut.run : démarre Netty)
    │   │   ├── noyau/                  (hérité des ép. 1-3)
    │   │   │   ├── SequenceAllumage.java   (+ sondesLancees())
    │   │   │   ├── derivation/
    │   │   │   ├── energie/
    │   │   │   ├── exploration/
    │   │   │   ├── horloge/
    │   │   │   ├── survie/
    │   │   │   └── tableaudebord/
    │   │   └── sas/                    (nouveau : couche REST)
    │   │       ├── controller/         StationController (HTTP)
    │   │       ├── service/            StationService (métier)
    │   │       └── dto/                EtatStation (@Serdeable)
    │   └── resources/
    │       ├── application.yml         (port 8204)
    │       ├── application-mission.yml
    │       └── logback.xml
    └── test
        ├── java/fr/eletutour/station
        │   ├── noyau/                  (tests ép. 1-3)
        │   └── sas/controller/         StationControllerTest
        └── resources/
            └── application-test.yml    (port aléatoire pour les tests)
```

## Et après ?

L'épisode 5 met la quarantaine en place : valider les entrées à la compilation et gérer les erreurs proprement.
