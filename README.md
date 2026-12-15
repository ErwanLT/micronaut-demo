[![build](https://github.com/ErwanLT/micronaut-demo/actions/workflows/build.yml/badge.svg)](https://github.com/ErwanLT/micronaut-demo/actions/workflows/build.yml)
[![Java](https://img.shields.io/badge/Java-25-blue.svg?logo=java)](https://www.java.com)
[![Micronaut](https://img.shields.io/badge/Micronaut-5.2-blue.svg)](https://micronaut.io)

# Micronaut Demo : la Station AOT-1

Projet de démonstration des fonctionnalités de Micronaut, sous la forme d'une série d'épisodes qui assemblent une
station orbitale, module par module.

## Sommaire

- [Démarrer ici](#démarrer-ici)
- [Le fil rouge : la Station AOT-1](#le-fil-rouge--la-station-aot-1)
- [La station](#la-station)
- [Les explorations](#les-explorations)
- [Pistes envisagées](#pistes-envisagées)

## Démarrer ici

### Prérequis

| Outil | Version | Nécessaire pour |
|---|---|---|
| JDK | 25 | Tous les modules |
| Maven | — | Inutile : le wrapper `./mvnw` est fourni |
| Docker | — | Test Resources (PostgreSQL ép. 9 à 15, MongoDB expl. 4, Kafka expl. 5), stack d'observabilité (ép. 14 et 15), Ollama (expl. 7) |
| GraalVM | 25 | Compilation native (ép. 15) |

### Organisation du projet

La série a deux formes de modules Maven, tous autonomes :

- **Les épisodes de la station** (`epNN-…`) forment un tronc linéaire. Chacun reprend le code de l'épisode précédent
  et y ajoute une section de la station. Le dernier compile la station complète en natif.
- **Les explorations** (`explNN-…`) bifurquent. La station envoie une mission sur une planète : le module part d'un
  épisode du tronc (colonne « Part de ») et explore une technologie qui n'a pas vocation à rester à bord. GraphQL,
  MongoDB ou Kafka vivent ainsi dans leur propre module, sans alourdir la station.

```
micronaut-demo/
├── ep01-noyau-central/
├── ep02-tableau-de-bord/
├── …
├── ep15-blindage-titane/
├── expl01-orbis/
├── expl02-ferrum/
├── expl03-tempestas/
├── expl04-geode/
├── expl05-echo/
├── expl06-rubra/
└── expl07-oracula/
```

### Construire et tester l'ensemble

```bash
./mvnw clean verify
```

### Lancer un épisode

Depuis la racine :

```bash
./mvnw -pl ep04-sas-amarrage mn:run
```

### Ports

Chaque module qui expose une API déclare son propre port (`micronaut.server.port`) : on peut en lancer plusieurs en
même temps. Les épisodes de la station utilisent `82NN`, les explorations `83NN`. Les modules sans serveur HTTP n'en
ont pas.

| Port | Module |
|---|---|
| — | `ep01-noyau-central`, `ep02-tableau-de-bord`, `ep03-circuits-derivation`, `expl06-rubra` (pas de serveur HTTP) |
| `8204` | `ep04-sas-amarrage` |
| `8205` | `ep05-quarantaine` |
| `8206` | `ep06-manuel-de-bord` |
| `8207` | `ep07-baie-communication` |
| `8208` | `ep08-boucliers-deflecteurs` |
| `8209` | `ep09-archives-cryogeniques` |
| `8210` | `ep10-memoire-tampon` |
| `8211` | `ep11-badge-equipage` |
| `8212` | `ep12-controle-acces` |
| `8213` | `ep13-horloge-mission` |
| `8214` | `ep14-balises-telemetriques` |
| `8215` | `ep15-blindage-titane` |
| `8301` | `expl01-orbis` |
| `8302` | `expl02-ferrum` |
| `8303` | `expl03-tempestas` |
| `8304` | `expl04-geode` |
| `8305` | `expl05-echo` |
| `8307` | `expl07-oracula` |

### Ce que la CI couvre, et ce qu'elle ne couvre pas

La CI ([`.github/workflows/build.yml`](.github/workflows/build.yml)) construit et teste chaque module en **mode JVM**,
à chaque push sur `main` et à chaque pull request. Un job par module, en parallèle : la liste est lue dans le
`pom.xml` racine. La compilation native GraalVM n'y est pas exécutée (temps de
build) : elle se lance en local. Comme tout le propos de la série est de se passer de la réflexion, chaque épisode
de la station doit pouvoir compiler en natif au fil du tronc, pas seulement à l'épisode 15 :

```bash
./mvnw -pl ep04-sas-amarrage package -Dpackaging=native-image
```

Les explorations ne prennent pas cet engagement : aucune n'a été essayée en image native, et chacune le dit dans son
README.

Un job de la CI contrôle aussi la **dérive du code hérité**. Chaque module recopie son module source (l'épisode
précédent, ou l'épisode de départ d'une exploration) : un correctif dans un fichier hérité doit donc être recopié dans
tous les modules qui en descendent. [`scripts/derive.sh`](scripts/derive.sh) compare chaque fichier hérité à sa
source. Les écarts voulus sont listés dans [`scripts/derive-acceptee.tsv`](scripts/derive-acceptee.tsv), avec
l'empreinte de leur diff et leur raison. Si l'un des deux côtés change, le contrôle échoue. Après une modification
voulue :

```bash
scripts/derive.sh --accepter
```

Il reste alors à relire la liste et à écrire la raison des nouveaux écarts.

## Le fil rouge : la Station AOT-1

La Station AOT-1 est une station orbitale qu'on assemble module par module. Chaque épisode ajoute une section de la
station, et chaque section illustre une fonctionnalité que Micronaut résout **à la compilation** plutôt qu'au
démarrage : injection de dépendances, sérialisation, requêtes SQL, intercepteurs. La dernière étape fige la station
complète en binaire natif.

Depuis son orbite, la station envoie aussi des missions d'exploration. Chaque planète visitée est l'occasion d'essayer
une technologie à part, sans l'embarquer définitivement à bord.

## La station

*Articles à venir, sauf mention contraire.* Chaque épisode part du précédent.

| Épisode | Module de la station | Titre envisagé | Concept Micronaut et angle technique |
|---|---|---|---|
| [Ép. 1](ep01-noyau-central) | Le Noyau Central | Assemblage en cale sèche : poser le noyau de la Station AOT-1 | Injection de dépendances à la compilation : `@Singleton`, `@Prototype`, qualifieurs, `@Factory`, cycle de vie, événements. Les classes `$Definition` générées sans réflexion. |
| [Ép. 2](ep02-tableau-de-bord) | Le Tableau de Bord | Régler les instruments avant le décollage | Configuration : `application.yml`, `@ConfigurationProperties`, `@Value`, environnements et beans conditionnels (`@Requires`). |
| [Ép. 3](ep03-circuits-derivation) | Les Circuits de Dérivation | Dériver le courant : intercepter sans proxy | AOP à la compilation : annotations `@Around` et `MethodInterceptor` maison. La mécanique qu'utiliseront `@Retryable`, `@Cacheable` ou `@Secured`. |
| [Ép. 4](ep04-sas-amarrage) | Le Sas d'Amarrage | Ouvrir le sas : communiquer avec l'extérieur sans perdre d'oxygène | Contrôleurs REST (`@Controller`) et Micronaut Serde : JSON sans réflexion, alternative à Jackson Databind. |
| [Ép. 5](ep05-quarantaine) | La Quarantaine | Contrôle sanitaire au sas : refuser ce qui ne doit pas entrer | Validation générée à la compilation (`@Valid`, contraintes Jakarta, contrainte maison) et gestion d'erreurs centralisée (`ExceptionHandler`, `problem+json`). |
| [Ép. 6](ep06-manuel-de-bord) | Le Manuel de Bord | Rédiger le manuel sans quitter le poste | OpenAPI générée à la compilation et Swagger UI, réponses d'erreur documentées. |
| [Ép. 7](ep07-baie-communication) | La Baie de Communication | Relais longue portée : interroger les sondes voisines | Client HTTP déclaratif (`@Client`) : interfaces typées dont l'implémentation est générée à la compilation. |
| [Ép. 8](ep08-boucliers-deflecteurs) | Les Boucliers Déflecteurs | Pluie de météorites : encaisser les pannes en orbite | Résilience (`@Retryable`, `@CircuitBreaker`, `@Fallback`) appliquée au client de l'épisode 7. |
| [Ép. 9](ep09-archives-cryogeniques) | Les Archives Cryogéniques | La salle des registres : stocker le journal de bord | Micronaut Data JDBC, migrations Flyway et Test Resources. Requêtes SQL générées à la compilation depuis les interfaces de repository. |
| [Ép. 10](ep10-memoire-tampon) | La Mémoire Tampon | Garder les relevés à portée de main | Cache avec Micronaut Cache (Caffeine) : `@Cacheable`, `@CacheInvalidate`, `@CachePut`. |
| [Ép. 11](ep11-badge-equipage) | Le Badge d'Équipage | Présenter son badge au sas | Micronaut Security en Basic Auth : `@Secured`, règles d'accès par rôle, `AuthenticationProvider` avec des membres d'équipage en mémoire, puis en base. |
| [Ép. 12](ep12-controle-acces) | Le Contrôle d'Accès | Filtrer les équipages au sas de sécurité | Micronaut Security JWT : endpoint de login, jetons signés, rôles dans les claims, jeton de rafraîchissement. |
| [Ép. 13](ep13-horloge-mission) | L'Horloge de Mission | Les rondes de l'équipage | Tâches planifiées : `@Scheduled` (`fixedDelay` mesuré contre `fixedRate`, `cron`), `TaskScheduler` pour un rappel programmé à la demande, pool `scheduled`. |
| [Ép. 14](ep14-balises-telemetriques) | Les Balises Télémétriques | Surveiller le pouls de la station en temps réel | Observabilité : Micrometer, health checks, OpenTelemetry, stack Prometheus, Jaeger et Grafana. |
| [Ép. 15](ep15-blindage-titane) | Le Blindage Titane (final) | Compactage moléculaire : figer la Station AOT-1 en binaire natif | GraalVM Native Image et module `micronaut-aot` : compiler la station complète en natif et mesurer les gains, en préparation du benchmark Spring Boot vs Quarkus vs Micronaut (partie 2). |

## Les explorations

*Articles à venir.* Chaque exploration part d'un épisode du tronc et vit dans son propre module.

La station envoie une mission sur une planète. Chaque exploration part d'un épisode de la station et n'y revient pas.

| Exploration | Part de | Planète | Titre envisagé | Concept Micronaut et angle technique |
|---|---|---|---|---|
| [Expl. 1](expl01-orbis) | Ép. 9 | Orbis, la planète-bibliothèque | Interroger des archives extraterrestres à la carte | GraphQL avec `micronaut-graphql` : schéma, requêtes, mutations, résolution du N+1 par lot. |
| [Expl. 2](expl02-ferrum) | Ép. 9 | Ferrum, l'avant-poste minier | Afficher l'état de la mine sur le terminal du poste | Rendu côté serveur avec Micronaut Views (templates, formulaires). |
| [Expl. 3](expl03-tempestas) | Ép. 4 | Tempestas, la planète des orages | Garder le contact sous la tempête | Temps réel : WebSocket (`@ServerWebSocket`) et Server-Sent Events. |
| [Expl. 4](expl04-geode) | Ép. 4 | Géode, la planète aux échantillons | Ranger des prélèvements qui ne se ressemblent pas | Micronaut Data MongoDB : documents, sous-documents, requêtes dérivées et Test Resources. |
| [Expl. 5](expl05-echo) | Ép. 9 | Écho, la lune relais | Transmettre sans attendre de réponse | Messaging avec Micronaut Kafka : `@KafkaClient`, `@KafkaListener`, reprise sur erreur et Test Resources. |
| [Expl. 6](expl06-rubra) | Ép. 1 | Rubra, la planète rouge | Piloter le rover au clavier | Application en ligne de commande avec Micronaut Picocli. |
| [Expl. 7](expl07-oracula) | Ép. 9 | Oracula, la planète des ruines | Consulter l'oracle des ruines | Micronaut LangChain4j : service IA déclaratif, outils branchés sur les archives, LLM local avec Ollama. |

## Pistes envisagées

Sujets qui pourraient rejoindre la série plus tard :

- **Micronaut Data R2DBC** : version réactive des Archives Cryogéniques.
- **OAuth2 et OpenID Connect** : suite du Contrôle d'Accès, avec un fournisseur d'identité externe.
- **gRPC** : une autre façon de faire parler la station avec une base au sol, en exploration.
- **Internationalisation** : `MessageSource` et messages traduits.
