[![Java](https://img.shields.io/badge/Java-25-blue.svg?logo=java)](https://www.java.com)
[![Micronaut](https://img.shields.io/badge/Micronaut-5.2-blue.svg)](https://micronaut.io)

# Micronaut Demo : la Station AOT-1

Projet de démonstration des fonctionnalités de Micronaut, sous la forme d'une série en huit épisodes.

## Sommaire

- [Démarrer ici](#démarrer-ici)
- [Le fil rouge : la Station AOT-1](#le-fil-rouge--la-station-aot-1)
- [Les épisodes](#les-épisodes)
- [Pistes envisagées](#pistes-envisagées)

## Démarrer ici

### Prérequis

| Outil | Version | Nécessaire pour |
|---|---|---|
| JDK | 25 | Tous les épisodes |
| Maven | — | Inutile : le wrapper `./mvnw` est fourni |
| Docker | — | Test Resources (base de données de l'épisode 4, stack d'observabilité de l'épisode 7) |
| GraalVM | 25 | Compilation native (épisode 8) |

### Organisation du projet

Chaque épisode est un **module Maven autonome** : l'épisode N reprend le code de l'épisode N‑1 et y ajoute sa brique.
On peut donc commencer la lecture à n'importe quel épisode, lancer chaque module seul, et la CI teste chaque étape de
la construction de la station.

```
micronaut-demo/
├── ep01-noyau-central/
├── ep02-sas-amarrage/
├── ep03-baie-communication/
├── ep04-archives-cryogeniques/
├── ep05-boucliers-deflecteurs/
├── ep06-controle-acces/
├── ep07-balises-telemetriques/
└── ep08-blindage-titane/
```

### Construire et tester l'ensemble

```bash
./mvnw clean verify
```

### Lancer un épisode

Depuis la racine :

```bash
./mvnw -pl ep02-sas-amarrage mn:run
```

### Ports

Chaque épisode qui expose une API déclare son propre port (`micronaut.server.port`) : on peut en lancer plusieurs en
même temps. L'épisode 1 n'a pas de serveur HTTP, donc pas de port.

| Port | Épisode |
|---|---|
| — | `ep01-noyau-central` (pas de serveur HTTP) |
| `8202` | `ep02-sas-amarrage` |
| `8203` | `ep03-baie-communication` |
| `8204` | `ep04-archives-cryogeniques` |
| `8205` | `ep05-boucliers-deflecteurs` |
| `8206` | `ep06-controle-acces` |
| `8207` | `ep07-balises-telemetriques` |
| `8208` | `ep08-blindage-titane` |

### Ce que la CI couvre, et ce qu'elle ne couvre pas

La CI construit et teste chaque module en **mode JVM**. La compilation native GraalVM n'y est pas exécutée (temps de
build) : elle se lance en local. Comme tout le propos de la série est de se passer de la réflexion, chaque module
doit pouvoir compiler en natif au fil des épisodes, pas seulement à l'épisode 8 :

```bash
./mvnw -pl ep02-sas-amarrage package -Dpackaging=native-image
```

## Le fil rouge : la Station AOT-1

La Station AOT-1 est une station orbitale qu'on assemble module par module. Chaque épisode ajoute une section de la
station, et chaque section illustre une fonctionnalité que Micronaut résout **à la compilation** plutôt qu'au
démarrage : injection de dépendances, sérialisation, requêtes SQL, intercepteurs. La dernière étape fige la station en
binaire natif.

## Les épisodes

| Épisode | Module de la station | Titre envisagé | Concept Micronaut et angle technique |
|---|---|---|---|
| [Ep. 1](ep01-noyau-central) | Le Noyau Central (Core) | Assemblage en cale sèche : poser le noyau de la Station AOT-1 | Injection de dépendances à la compilation (`@Singleton`, `BeanDefinition`). Découvrir sous le capot comment Micronaut génère les beans sans réflexion avant le lancement. |
| [Ep. 2](ep02-sas-amarrage) | Le Sas d'Amarrage (API & Serde) | Ouvrir le sas : communiquer avec l'extérieur sans perdre d'oxygène | Contrôleurs REST (`@Controller`) et Micronaut Serde. Sérialisation/désérialisation JSON sans réflexion (alternative à Jackson Databind) pour économiser la RAM. |
| [Ep. 3](ep03-baie-communication) | La Baie de Communication | Relais longue portée : interroger les sondes voisines | Client HTTP déclaratif (`@Client`). Créer des interfaces typées pour consommer des API externes (données télémétriques, météo spatiale). |
| [Ep. 4](ep04-archives-cryogeniques) | Les Archives Cryogéniques | La salle des registres : stocker le journal de bord | Micronaut Data JDBC, migrations Flyway et Test Resources. Requêtes SQL générées à la compilation depuis les interfaces `CrudRepository`, sans réflexion ni proxy dynamique. |
| [Ep. 5](ep05-boucliers-deflecteurs) | Les Boucliers Déflecteurs | Pluie de météorites : encaisser les pannes en orbite | Résilience (`@Retryable`, `@CircuitBreaker`, `@Fallback`) appliquée au client de l'épisode 3. Protéger la station quand un service externe ne répond plus. |
| [Ep. 6](ep06-controle-acces) | Le Contrôle d'Accès | Filtrer les équipages au sas de sécurité | Micronaut Security JWT. Sécuriser les endpoints de commande de la station par rôles et jetons. |
| [Ep. 7](ep07-balises-telemetriques) | Les Balises Télémétriques | Surveiller le pouls de la station en temps réel | Observabilité (Micrometer, health checks, OpenTelemetry). Exposer les métriques vitales (oxygène, énergie, latence) de la station. |
| [Ep. 8](ep08-blindage-titane) | Le Blindage Titane (Final) | Compactage moléculaire : figer la Station AOT-1 en binaire natif | GraalVM Native Image et module `micronaut-aot`. Compiler toute la station en exécutable natif, en préparation du benchmark Spring Boot vs Quarkus vs Micronaut (partie 2). |

*Articles à venir.*

## Pistes envisagées

Sujets à intégrer dans un épisode existant ou à traiter à part :

- **Configuration et beans conditionnels** (épisode dédié, à placer dans la série) : `@ConfigurationProperties`, `@Requires`, environnements.
- **AOP à la compilation** : `@Around` et intercepteurs, la mécanique derrière `@Retryable` et `@CircuitBreaker`.
- **Tests** : `@MicronautTest` et Test Resources (l'équivalent des Dev Services de Quarkus).
- **Validation, gestion d'erreurs et OpenAPI** : validation à la compilation, `ExceptionHandler` et `problem+json`, OpenAPI générée au build.
- **Micronaut Data R2DBC** : version réactive des Archives Cryogéniques.
- **OAuth2** : suite du Contrôle d'Accès.
