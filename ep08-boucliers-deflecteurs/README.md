# Épisode 8 : les Boucliers Déflecteurs 🛡️

![Couverture — Épisode 8 : les Boucliers Déflecteurs](cover.jpg)

> *« En orbite, les pannes ne sont pas une exception. Une pluie de météorites coupe une sonde ? La station
> insiste un peu, puis se protège, et se contente du dernier relevé connu. »*

Huitième module de la Station AOT-1. On repart de la baie de communication (ép. 7) et on protège le client des
sondes voisines : **nouvelles tentatives**, **disjoncteur** et **repli**, avec `@CircuitBreaker`, `@Recoverable` et
`@Fallback`.

## Concept : les boucliers

| Élément de la station | Équivalent technique |
|---|---|
| Insister après un impact | Les nouvelles tentatives de `@CircuitBreaker` (`attempts`, `delay`) |
| Lever les boucliers | Le disjoncteur s'ouvre : plus aucun appel vers les sondes jusqu'au réarmement (`reset`) |
| Le dernier contact connu | `DernierContactConnu`, un bean `@Fallback` qui implémente le client |
| Le voyant du bouclier | `TableauBouclier`, qui écoute `CircuitOpenEvent` et `CircuitClosedEvent`, exposé sur `/baie/bouclier` |
| La pluie de météorites | `PluieDeMeteorites` dans le simulateur : chaque sonde échoue à ses n prochains appels |
| Le canal radio (port) | `micronaut.server.port: 8208` |

## Lancer la station et déclencher une pluie de météorites

```bash
./mvnw -pl ep08-boucliers-deflecteurs mn:run
```

Un premier relevé, puis une panne brève de deux appels :

```bash
curl http://localhost:8208/baie/releves/ALPHA
curl -X POST 'http://localhost:8208/voisinage/sondes/meteorites?pannes=2'
curl http://localhost:8208/baie/releves/ALPHA
```

Les deux échecs sont absorbés par les nouvelles tentatives : le relevé arrive, frais. Une panne longue maintenant :

```bash
curl -X POST 'http://localhost:8208/voisinage/sondes/meteorites?pannes=50'
curl http://localhost:8208/baie/releves/ALPHA     # le dernier relevé connu, horodatage inchangé
curl http://localhost:8208/baie/bouclier          # {"disjoncteur":"OPEN"}
curl -i http://localhost:8208/baie/releves/BETA   # 503 : injoignable, et rien en mémoire
```

```
HTTP/1.1 503 Service Unavailable
content-type: application/problem+json

{"type":"https://station-aot1.example/problemes/sondes-injoignables","title":"Sondes injoignables","status":503,"detail":"sonde BETA injoignable, aucun relevé en mémoire","instance":"/baie/releves/BETA","indicatif":"BETA"}
```

Dans les logs, le message entre parenthèses est la réponse brute de la sonde touchée (le simulateur ne détaille
pas ses pannes) :

```
WARN  f.e.s.c.TableauBouclier - Boucliers levés : disjoncteur ouvert sur releve ({"type":"about:blank","status":503})
WARN  f.e.s.c.DernierContactConnu - Sonde ALPHA injoignable : dernier relevé connu du 2026-12-15T06:24:48.952619Z
WARN  f.e.s.c.DernierContactConnu - Sonde BETA injoignable : aucun relevé en mémoire
```

Fin de la pluie. Après le délai de réarmement (10 s), le premier appel referme le disjoncteur :

```bash
curl -X DELETE http://localhost:8208/voisinage/sondes/meteorites
sleep 10
curl http://localhost:8208/baie/releves/ALPHA     # relevé frais
curl http://localhost:8208/baie/bouclier          # {"disjoncteur":"CLOSED"}
```

```
INFO  f.e.s.c.TableauBouclier - Boucliers baissés : disjoncteur refermé sur releve
```

Par le jar, et les tests :

```bash
./mvnw -pl ep08-boucliers-deflecteurs -am package -DskipTests
java -jar ep08-boucliers-deflecteurs/target/ep08-boucliers-deflecteurs-1.0-SNAPSHOT.jar
./mvnw -pl ep08-boucliers-deflecteurs -am test
```

## Les concepts, un par un

### Le disjoncteur sur le client

```java
@Client(id = "sondes-voisines")
@Recoverable
public interface SondesVoisinesClient {

    @Get("/voisinage/sondes/{indicatif}/releve")
    @CircuitBreaker(attempts = "${station.baie.bouclier.tentatives:2}",
            delay = "${station.baie.bouclier.delai:200ms}",
            reset = "${station.baie.bouclier.rearmement:10s}")
    Optional<Releve> releve(String indicatif);
}
```

`@CircuitBreaker` est un `@Retryable` qui retient ses échecs :

- `attempts = 2` : **deux nouvelles tentatives** après le premier échec, soit trois appels au total. Le test
  `lesNouvellesTentativesAbsorbentUnePanneBreve` compte les appels reçus par la sonde pour le vérifier ;
- `delay = 200ms` : l'attente entre deux tentatives ;
- quand toutes les tentatives échouent, le disjoncteur **s'ouvre** : pendant `reset` (10 s), chaque appel échoue
  aussitôt, sans solliciter la sonde. Ensuite, un appel d'essai est autorisé ; s'il réussit, le disjoncteur se
  referme.

Les valeurs viennent de la configuration, avec une valeur par défaut, grâce aux expressions `${...}` dans les
attributs. Les tests les raccourcissent (réarmement en 300 ms).

Un 404 n'est pas une panne : le client renvoie un `Optional` vide, sans exception, donc sans nouvelle tentative.

### Le repli : `@Recoverable` et `@Fallback`

```java
@Fallback
public class DernierContactConnu implements SondesVoisinesClient {

    @Override
    public Optional<Releve> releve(String indicatif) {
        return memoire.dernier(indicatif);
    }
}
```

Le repli implémente la même interface que le client. Quand l'appel échoue (tentatives épuisées, ou disjoncteur
ouvert), Micronaut appelle le bean `@Fallback` à la place. Ici, il rend le dernier relevé reçu de la sonde, que
`BaieCommunication` retient dans `MemoireReleves` à chaque succès. L'horodatage du relevé dit son âge.

**`@Recoverable` est indispensable.** Sans lui, le `@Fallback` est ignoré : l'exception 503 remonte jusqu'à
l'appelant. C'est ce qu'ont montré les premiers tests, avant l'ajout de l'annotation sur l'interface.

### 503 plutôt que 404

Sans relevé en mémoire, le repli renvoie un `Optional` vide. Le pupitre le traduisait en 404, comme pour une sonde
inconnue : un client n'aurait pas pu distinguer « cette sonde n'existe pas » de « les sondes sont injoignables ».
Quand le disjoncteur est ouvert, le pupitre répond donc **503**, avec un second refus de la baie à côté de
`SondeInconnueException` (ép. 7) :

```java
return baie.releve(indicatif).orElseThrow(() -> baie.etatBouclier() == CircuitState.OPEN
        ? new SondesInjoignablesException(indicatif)
        : new SondeInconnueException(indicatif));
```

`RefusBaie` est scellée : l'ajout de `SondesInjoignablesException` passe par sa clause `permits`. Le même
`RefusBaieHandler` produit le `ProblemeBaie`, et le manuel de bord documente le 503 avec ce record.

### Le voyant : les événements du disjoncteur

Micronaut n'offre pas de méthode publique pour lire l'état d'un disjoncteur. Il publie en revanche des événements,
qu'on écoute comme `StartupEvent` à l'ép. 1 :

```java
@EventListener
void ouvert(CircuitOpenEvent event) {
    etat = CircuitState.OPEN;
    LOG.warn("Boucliers levés : disjoncteur ouvert sur {} ({})", ...);
}

@EventListener
void ferme(CircuitClosedEvent event) {
    etat = CircuitState.CLOSED;
    ...
}
```

### Un seul disjoncteur pour toutes les sondes

Le disjoncteur est attaché à la **méthode** `releve`, pas à l'indicatif passé en paramètre. Une panne d'ALPHA ouvre
donc le disjoncteur pour BETA aussi, pourtant saine : `leDisjoncteurEstCommunAToutesLesSondes` le montre. Pour des
sondes indépendantes, il faudrait un client (ou une méthode) par sonde.

## Sous le capot

Les boucliers sont, encore, l'AOP de l'épisode 3. `@CircuitBreaker` et `@Recoverable` sont des annotations
`@Around` : leurs intercepteurs (`DefaultRetryInterceptor`, `RecoveryInterceptor`) s'ajoutent à
`HttpClientIntroductionAdvice` dans la classe `SondesVoisinesClient$Intercepted` générée à la compilation. C'est la
« mécanique qu'utiliseront `@Retryable` et `@Cacheable` » annoncée dans l'épisode 3.

Le module ajoute la dépendance `io.micronaut:micronaut-retry`.

## Les tests

`BoucliersDeflecteursTest` reprend la sonde distante de l'ép. 7, et pilote sa `PluieDeMeteorites` :

| Test | Ce qu'il montre |
|---|---|
| `uneSondeSaineRepondDuPremierCoup` | un seul appel quand tout va bien |
| `lesNouvellesTentativesAbsorbentUnePanneBreve` | 2 pannes : 3 appels, relevé frais |
| `sansMemoireLeRepliNeRenvoieRien` | panne longue, jamais de relevé : `Optional` vide |
| `leRepliRenvoieLeDernierReleveConnu` | panne longue après un succès : le même relevé |
| `leDisjoncteurSOuvreEtNAppellePlusLaSonde` | disjoncteur ouvert : la sonde ne reçoit plus rien |
| `leDisjoncteurSeRearmeQuandLaSondeRevient` | après `reset`, retour à `CLOSED` |
| `leDisjoncteurEstCommunAToutesLesSondes` | BETA coupée par la panne d'ALPHA |
| `leVoyantDuBouclierEstVisibleParHttp` | 503 détaillé et `{"disjoncteur":"OPEN"}` par HTTP |

`@MicronautTest(rebuildContext = true)` redémarre la station entre les tests : chacun commence avec un disjoncteur
fermé et une mémoire vide.

## Architecture du module

```
ep08-boucliers-deflecteurs/
└── src/main/java/fr/eletutour/station
    ├── communication/
    │   ├── SondesVoisinesClient     (+ @Recoverable, @CircuitBreaker)
    │   ├── DernierContactConnu      (nouveau : @Fallback)
    │   ├── MemoireReleves           (nouveau : derniers relevés)
    │   ├── TableauBouclier          (nouveau : écoute les événements du disjoncteur)
    │   ├── BaieCommunication        (+ mémorise les relevés)
    │   ├── BaieCommunicationController  (/baie/releves, /baie/bouclier, 503)
    │   └── erreur/                  (+ SondesInjoignablesException)
    └── voisinage/
        ├── PluieDeMeteorites        (nouveau : pannes à la demande)
        └── SondeVoisineController   (+ POST/DELETE /voisinage/sondes/meteorites)
```

## Et après ?

L'épisode 9 ouvre les archives cryogéniques : le journal de bord part en base de données, avec Micronaut Data JDBC,
Flyway et Test Resources.
