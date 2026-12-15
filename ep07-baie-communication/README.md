# Épisode 7 : la Baie de Communication 📡

![Couverture — Épisode 7 : la Baie de Communication](cover.jpg)

> *« Jusqu'ici, la station répondait. Désormais, elle appelle : les sondes voisines ont des relevés à transmettre,
> et la baie de communication les interroge. »*

Septième module de la Station AOT-1. On repart du manuel de bord (ép. 6) et on ajoute la **baie de communication** :
un client HTTP **déclaratif**, une simple interface annotée `@Client`, dont l'implémentation est générée à la
compilation.

## Concept : la baie

| Élément de la station | Équivalent technique |
|---|---|
| L'antenne vers les sondes | L'interface `SondesVoisinesClient`, annotée `@Client(id = "sondes-voisines")` |
| L'annuaire des fréquences | `micronaut.http.services.sondes-voisines.url` dans `application.yml` |
| Le pupitre de la baie | `BaieCommunicationController`, sur `/baie/releves` |
| Les sondes voisines | `SondeVoisineController` : un simulateur embarqué, appelé par HTTP comme une sonde distante |
| Le canal radio (port) | `micronaut.server.port: 8207` |

## Lancer la station

```bash
./mvnw -pl ep07-baie-communication mn:run
```

```bash
curl http://localhost:8207/baie/releves
```

```json
[{"indicatif":"ALPHA","temperatureK":189.0,"radiationMsv":4.66,"horodatage":"2026-12-15T06:20:08.358694Z"},{"indicatif":"BETA","temperatureK":36.2,"radiationMsv":1.49,"horodatage":"2026-12-15T06:20:08.374402Z"},{"indicatif":"GAMMA","temperatureK":376.6,"radiationMsv":0.64,"horodatage":"2026-12-15T06:20:08.376159Z"}]
```

Les valeurs sont tirées au hasard par le simulateur. Une sonde inconnue répond 404, avec un problème détaillé :

```bash
curl -i http://localhost:8207/baie/releves/OMEGA
```

```
HTTP/1.1 404 Not Found
content-type: application/problem+json

{"type":"https://station-aot1.example/problemes/sonde-inconnue","title":"Sonde inconnue","status":404,"detail":"aucune sonde OMEGA en orbite","instance":"/baie/releves/OMEGA","indicatif":"OMEGA"}
```

Par le jar, et les tests :

```bash
./mvnw -pl ep07-baie-communication -am package -DskipTests
java -jar ep07-baie-communication/target/ep07-baie-communication-1.0-SNAPSHOT.jar
./mvnw -pl ep07-baie-communication -am test
```

## Les concepts, un par un

### Le client déclaratif

```java
@Client(id = "sondes-voisines")
public interface SondesVoisinesClient {

    /** Un 404 de la sonde devient un Optional vide. */
    @Get("/voisinage/sondes/{indicatif}/releve")
    Optional<Releve> releve(String indicatif);
}
```

Une interface, les mêmes annotations qu'un contrôleur (`@Get`, variables de chemin), et un type de retour : c'est
tout. Le corps JSON est désérialisé dans le record `Releve` par Serde (ép. 4). Avec un `Optional`, un 404 de la sonde
devient un `Optional.empty()` ; les autres erreurs (500, connexion refusée) restent des exceptions.

`micronaut-http-client` passe de la portée `test` à la portée `compile` dans le `pom.xml` : la station s'en sert en
production, plus seulement dans ses tests.

### L'adresse dans la configuration

```yaml
micronaut:
  http:
    services:
      sondes-voisines:
        url: http://localhost:8207
        read-timeout: 2s
```

L'`id` du client renvoie à cette entrée. Changer de sonde, c'est changer une ligne de configuration (ou la variable
d'environnement `MICRONAUT_HTTP_SERVICES_SONDES_VOISINES_URL`, comme à l'ép. 2).

### Le simulateur de sondes

Pour que l'épisode tourne sans autre service, la station embarque un simulateur dans le paquet `voisinage` :
`SondeVoisineController`, sur `/voisinage/sondes/{indicatif}/releve`. L'URL par défaut pointe vers la station
elle-même : la baie l'appelle par HTTP, exactement comme elle appellerait une sonde distante.

Le simulateur a sa propre classe, `ReleveEmis`. La station reçoit dans `Releve`. Les deux ne partagent que le JSON,
comme deux services séparés. Il est masqué du manuel de bord par `@Hidden`.

### Le 404 du pupitre

Côté client, le 404 de la sonde devient un `Optional` vide. Le pupitre pourrait le renvoyer tel quel : Micronaut
traduit un `Optional` vide en 404. Mais ce 404 du framework est muet, `{"type":"about:blank","status":404}`, comme
celui de l'ép. 5. Le pupitre lève donc un refus typé, sur le modèle des refus du sas :

```java
@Get("/{indicatif}")
public Releve releve(String indicatif) {
    return baie.releve(indicatif).orElseThrow(() -> new SondeInconnueException(indicatif));
}
```

`SondeInconnueException` étend `RefusBaie` (type, titre, statut, indicatif), et `RefusBaieHandler` en fait un
`ProblemeBaie`, au format `application/problem+json`. Le manuel de bord (ép. 6) documente ce 404 avec le même record.

### `@ExecuteOn(TaskExecutors.BLOCKING)`

```java
@Controller("/baie/releves")
@ExecuteOn(TaskExecutors.BLOCKING)
public class BaieCommunicationController { ... }
```

Le client renvoie un `Optional<Releve>` : l'appel est **bloquant**, il attend la réponse de la sonde. Sans
`@ExecuteOn`, la méthode du contrôleur s'exécute sur la boucle d'événements de Netty, et Micronaut refuse :

```
You are trying to run a BlockingHttpClient operation on a netty event loop thread. This is a common cause for bugs:
Event loops should never be blocked. You can either mark your controller as @ExecuteOn(TaskExecutors.BLOCKING),
or use the reactive HTTP client to resolve this bug.
```

`@ExecuteOn(TaskExecutors.BLOCKING)` déplace l'exécution sur un pool de threads prévu pour attendre.

## Sous le capot

Après compilation, le paquet `communication` contient une classe qui n'est écrite nulle part :

```bash
javap -cp ep07-baie-communication/target/classes 'fr.eletutour.station.communication.SondesVoisinesClient$Intercepted' | head -3
```

```
class fr.eletutour.station.communication.SondesVoisinesClient$Intercepted implements fr.eletutour.station.communication.SondesVoisinesClient, io.micronaut.aop.Introduced {
  public java.util.List $interceptorRegistrations();
  public java.util.Optional<fr.eletutour.station.communication.Releve> releve(java.lang.String);
```

C'est l'AOP de l'épisode 3, dans sa variante « introduction » : au lieu d'entourer une méthode existante, l'intercepteur
(`HttpClientIntroductionAdvice`) fournit le corps d'une méthode qui n'en a pas. Il lit les métadonnées générées
(route, paramètres, type de retour) et fait l'appel HTTP. Pas de proxy dynamique au démarrage, comme le ferait
Spring pour un client déclaratif (`@HttpExchange`, OpenFeign).

## Les tests

`BaieCommunicationTest` démarre **une seconde station** sur un port aléatoire, qui joue la sonde distante, et
branche le client dessus avec un `TestPropertyProvider` :

```java
@Override
public Map<String, String> getProperties() {
    sondeDistante = ApplicationContext.run(EmbeddedServer.class, Map.of("micronaut.server.port", "-1"));
    return Map.of("micronaut.http.services.sondes-voisines.url", sondeDistante.getURL().toString());
}
```

Les tests couvrent : le client qui interroge une sonde, l'`Optional` vide pour une sonde inconnue, la classe
`$Intercepted` générée, les relevés des trois sondes suivies via `/baie/releves`, et le 404 du pupitre, comparé en
entier au problème attendu.

## Architecture du module

```
ep07-baie-communication/
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── noyau/, sas/                (hérités)
    │   │   ├── communication/              (nouveau)
    │   │   │   ├── SondesVoisinesClient    (@Client, interface)
    │   │   │   ├── BaieCommunication       (service)
    │   │   │   ├── BaieCommunicationController
    │   │   │   ├── Releve                  (@Serdeable)
    │   │   │   └── erreur/                 RefusBaie, SondeInconnueException, RefusBaieHandler, ProblemeBaie
    │   │   └── voisinage/                  (nouveau : simulateur de sondes)
    │   │       ├── SondeVoisineController
    │   │       └── ReleveEmis
    │   └── resources/application.yml       (port 8207, micronaut.http.services, station.baie, voisinage)
    └── test/java/fr/eletutour/station
        └── communication/BaieCommunicationTest
```

## Et après ?

Une sonde peut tomber en panne. L'épisode 8 lève les boucliers déflecteurs : `@Retryable`, `@CircuitBreaker` et
`@Fallback` sur ce client.
