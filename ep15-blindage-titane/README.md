# Épisode 15 : le Blindage Titane 🛡️

![Couverture — Épisode 15 : le Blindage Titane](cover.jpg)

> *« Compactage moléculaire : la station entière, figée en un seul binaire. Reste à mesurer ce que le blindage
> apporte vraiment, et ce qu'il coûte. »*

Quinzième et dernier module de la ligne principale. On repart des balises télémétriques (ép. 14) et on compile la
**station complète** en image native avec **GraalVM Native Image**, puis on ajoute **Micronaut AOT**. Chaque gain
annoncé est mesuré, et les mesures disent aussi ce que le natif fait moins bien.

## Construire

```bash
# Jar JVM (AOT activé dans ce module : micronaut.aot.enabled=true)
./mvnw -pl ep15-blindage-titane package

# Jar JVM sans AOT, pour comparer
./mvnw -pl ep15-blindage-titane clean package -Dmicronaut.aot.enabled=false

# Binaire natif (GraalVM 25 comme JDK courant)
./mvnw -pl ep15-blindage-titane package -Dpackaging=native-image
./ep15-blindage-titane/target/ep15-blindage-titane
```

Le binaire lit sa configuration comme le jar : `DATASOURCES_DEFAULT_URL`, `DATASOURCES_DEFAULT_USERNAME`,
`DATASOURCES_DEFAULT_PASSWORD` pour la base (voir l'ép. 9), `OTEL_TRACES_EXPORTER=none` sans collecteur.

## Ce qui fonctionne en natif

Tout ce que la station a appris en quatorze épisodes, vérifié sur le binaire : état de la station, `/login` et
`/oauth/access_token` (JWT), amarrage (201), refus typés (400 de validation, 409, 401, 404 `sonde-inconnue`),
journal en base avec les 3 migrations Flyway appliquées, baie et simulateur de sondes, ronde planifiée,
`/health`, `/prometheus`, la spécification OpenAPI et Swagger UI. La réponse 400 est identique à celle du jar.

Ce que le natif dit au démarrage :

- `JvmGcMetrics - GC notifications will not be available` : les métriques de ramasse-miettes de l'ép. 14
  n'existent pas en natif.
- `ClassPathScanner - Unable to scan location: /db/migration (unsupported protocol: resource)`, deux fois : le
  scanner de Flyway ne sait pas lire les ressources d'une image native. Le module Micronaut Flyway trouve quand même
  les migrations (« Successfully applied 3 migrations »). L'avertissement est sans effet.

Aucun fichier de configuration de réflexion n'a été écrit à la main pour le code de la station : les définitions de
beans, l'introspection et Serde sont générés à la compilation. Les bibliothèques (driver PostgreSQL, Flyway, Netty,
OpenTelemetry…) apportent leurs métadonnées ou les reçoivent du dépôt
[graalvm-reachability-metadata](https://github.com/oracle/graalvm-reachability-metadata), que le plugin
télécharge (`target/graalvm-reachability-metadata`). Ce n'est pas une garantie générale : chaque dépendance ajoutée
doit être vérifiée sur le binaire.

## Les mesures

Apple M3 Pro, GraalVM CE 25.0.2, PostgreSQL 18.6 en Docker. Médiane de 5 démarrages (plage entre parenthèses).
« Démarrage » est la valeur de `Startup completed in`, « première réponse » le temps entre le lancement du processus
et la première réponse 200 sur `/station/etat`. La charge : 500 `GET /station/etat` et 50 `GET /baie/releves`.

| | JVM | JVM + AOT | Natif | Natif + AOT |
|---|---|---|---|---|
| Démarrage | 1 100 ms (1 021–1 109) | 1 029 ms (1 015–1 082) | **90 ms** (85–195) | 221 ms (90–222) |
| Première réponse | 1 425 ms (1 400–1 504) | 1 399 ms (1 341–1 436) | **219 ms** (173–1 573) | 372 ms (174–374) |
| Mémoire au repos (RSS) | 239 Mo | 242 Mo | **113 Mo** | 110 Mo |
| Mémoire après la charge | 321 Mo | 322 Mo | **141 Mo** | 140 Mo |
| `POST /login` (PBKDF2) | **86 ms** | 86 ms | 694 ms | 696 ms |
| Artefact | 38,9 Mo (jar) | 38,9 Mo | 127,3 Mo | 127,3 Mo |
| Construction | quelques secondes | quelques secondes | 77 s à 2 min, 4,7 Go de mémoire | 2 min |

Ce que disent ces chiffres :

- **Le natif démarre 12 fois plus vite et occupe moitié moins de mémoire.** C'est le gain attendu, et il est là.
- **Le natif calcule 8 fois plus lentement.** PBKDF2 est du calcul pur. La JVM le recompile à chaud avec C2, en
  s'appuyant sur ce qu'elle observe ; l'image native est compilée d'avance, sans profil d'exécution (l'optimisation
  guidée par profil est réservée à Oracle GraalVM, pas à la version CE utilisée ici). Un `/login` passe de 86 à
  694 ms. Pour une application qui calcule beaucoup, le natif peut être un mauvais choix.
- **AOT n'apporte rien de mesurable ici**, ni sur la JVM (6 % de démarrage, dans le bruit) ni en natif (où les
  mesures sont bimodales, ~90 ou ~220 ms, sans lien net avec AOT).
- La première mesure du natif (1 573 ms) est le premier lancement du binaire juste après sa copie ; les suivants
  ne la retrouvent pas. La vérification d'un nouvel exécutable par macOS est l'explication probable, pas
  vérifiée.

### Le natif a trouvé un défaut de l'ép. 11

Avant correction, le binaire natif démarrait en **850 ms**. Le log montrait un trou de 767 ms pendant la création des
beans : `LecteurDeBadge` calculait dans son constructeur l'empreinte leurre de l'ép. 11 (600 000 itérations de
PBKDF2). En JVM, ce calcul coûte environ 80 ms et passait inaperçu ; en natif, 700 ms.

Le leurre est maintenant une constante, calculée une fois hors de l'application, avec le même nombre d'itérations
(donc la même durée de vérification pour un identifiant inconnu) :

```java
static final String EMPREINTE_LEURRE =
        "pbkdf2-sha256$600000$…";
```

`LecteurDeBadgeTest` vérifie que la construction du lecteur ne calcule plus aucune empreinte (vu en échec avant la
correction : `expected: <0> but was: <1>`).

## Micronaut AOT

AOT calcule au build ce que Micronaut ferait au démarrage. Il est activé par le pom et configuré par
`aot.properties` :

```properties
deduce.environment.enabled = true
cached.environment.enabled = true
known.missing.types.enabled = true
logback.xml.to.java.enabled = true
scan.reactive.types.enabled = true
netty.properties.enabled = true
property-source-loader.generate.enabled = false
sealed.property.source.enabled = false
```

Deux optimisations sont désactivées, après essai :

- **`property-source-loader.generate`** convertit `application.yml` en classe Java. Avec micronaut-aot 3.1.0, la
  classe est bien générée (`ApplicationYamlStaticPropertySource`), mais jamais enregistrée, et le chargeur YAML est
  exclu : le jar démarre sans sa configuration (`Could not resolve placeholder ${station.horloge.menage-jetons}`).
- **`sealed.property.source`**, en image native, échoue au build avec GraalVM 25 : un objet `ConstantPropertySources`
  se retrouve dans le tas de l'image alors que les classes sont désormais initialisées à l'exécution par défaut.

Même cause pour les autres optimisations en natif (`ClassUtils$Optimizations`, `PublishersOptimizations`) :
`src/main/resources/META-INF/native-image/fr.eletutour/ep15-blindage-titane/native-image.properties` les déclare
initialisées au build, avec les classes générées par AOT.

Les variables d'environnement restent lues au démarrage avec AOT : `STATION_HORLOGE_RONDE_SONDES=1s` donne bien
trois rondes en trois secondes.

## Les tests

Les 116 tests du module tournent sur la JVM, dont `LecteurDeBadgeTest` (2), nouveau. Le binaire natif a été vérifié
à la main, route par route (liste ci-dessus). Les tests n'ont pas été exécutés en natif.

## Architecture du module

```
ep15-blindage-titane/
├── aot.properties                          (optimisations Micronaut AOT)
├── observabilite/                          (stack de l'ép. 14, cible sur le port 8215)
└── src/main
    ├── java/fr/eletutour/station/badge/LecteurDeBadge   (leurre constant)
    └── resources/
        ├── application.yml                 (port 8215)
        └── META-INF/native-image/fr.eletutour/ep15-blindage-titane/native-image.properties
```

## Et après ?

La ligne principale de la station s'arrête ici. Deux suites partent de ce module et des précédents :

- **Les explorations** (voir le [README racine](../README.md#les-explorations)) : chaque mission part d'un épisode
  du tronc et essaie une technologie qui ne reste pas à bord. GraphQL et Micronaut Views depuis l'ép. 9, WebSocket et
  MongoDB depuis l'ép. 4, Kafka et LangChain4j depuis l'ép. 9, Picocli depuis l'ép. 1.
- **Le benchmark Spring Boot, Quarkus et Micronaut (partie 2)** : les mesures de cet épisode servent de base, avec le
  même protocole (machine décrite, médiane de 5 démarrages, plages publiées, pertes chiffrées comme les gains).
