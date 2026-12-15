# Épisode 2 : le Tableau de Bord 🧭

![Couverture — Épisode 2 : le Tableau de Bord](cover.jpg)

> *« Avant le décollage, on ne tourne pas des vis au hasard : on règle les instruments selon la mission.
> La station lit son plan de vol, et chaque cadran prend la bonne valeur. »*

Deuxième module de la Station AOT-1. On repart du noyau de l'épisode 1 et on y ajoute le **tableau de bord** :
la configuration. Le code qui lie les propriétés aux objets et les conditions qui décident si un bean existe
sont générés à la compilation. Au démarrage, Micronaut n'a plus qu'à lire les valeurs et évaluer ces conditions,
sans réflexion ni scan du classpath.

## Concept : le plan de vol

| Élément de la station | Équivalent technique |
|---|---|
| Le plan de vol par défaut | `application.yml` (`station.*`) |
| Le tableau de bord typé | `@ConfigurationProperties("station")` |
| Le canal radio, lu au cadran | `@Value("${station.canal-communication:UHF-1}")` avec valeur par défaut |
| Les réglages des sources d'énergie | `@Property` sur les paramètres du constructeur (`station.reacteur.*`, `station.panneaux.*`) |
| Le profil « mission » | `application-mission.yml` + environnement `mission` |
| Un réglage forcé depuis le pupitre | variable d'environnement (`STATION_CANAL_COMMUNICATION`) |
| Le badge de mission, présent seulement en mission | `@Factory` conditionnée par `@Requires(env = "mission")` |

## Lancer la station

Depuis la racine du projet :

```bash
./mvnw -pl ep02-tableau-de-bord mn:run
```

```
INFO  f.e.s.n.SequenceAllumage - [1] Station AOT-1 — secteur Orbite basse terrestre — alerte VERT — canal UHF-1
INFO  f.e.s.n.SequenceAllumage - [2] Horloge de bord synchronisée : ...
INFO  f.e.s.n.SequenceAllumage - [3] Énergie : Réacteur à fusion (5000 kW), secours : Panneaux solaires (300 kW)
INFO  f.e.s.n.SequenceAllumage - [4] Support de vie : actif
INFO  f.e.s.n.SequenceAllumage - [5] Sondes lancées : ...
```

Pour lancer la station en profil « mission » (surcharge de l'alerte, 3 sondes, badge de mission) :

```bash
MICRONAUT_ENVIRONMENTS=mission ./mvnw -pl ep02-tableau-de-bord mn:run
```

La ligne de mission apparaît et le nombre de sondes passe à 3.

Comme à l'épisode 1, `mn:run` reste ouvert après l'arrêt de la station : le plugin surveille les sources pour
relancer l'application. `Ctrl+C` pour en sortir, ou bien lancer directement le jar :

```bash
./mvnw -pl ep02-tableau-de-bord package
java -jar ep02-tableau-de-bord/target/ep02-tableau-de-bord-1.0-SNAPSHOT.jar
```

Pour lancer les tests :

```bash
./mvnw -pl ep02-tableau-de-bord test
```

## Les concepts, un par un

### `@ConfigurationProperties` : un tableau de bord typé

Plutôt que d'injecter des chaînes éparses, on regroupe les réglages dans un objet. Un `record` suffit :
Micronaut lie les clés `kebab-case` du YAML aux composants du record (`niveau-alerte` → `niveauAlerte`).

```java
@ConfigurationProperties("station")
public record StationProperties(String nom, String secteur, NiveauAlerte niveauAlerte, int sondesAuDecollage) {
}
```

```yaml
station:
  nom: AOT-1
  secteur: Orbite basse terrestre
  niveau-alerte: VERT
  sondes-au-decollage: 2
  reacteur:
    nom: Réacteur à fusion
    puissance-kw: 5000
  panneaux:
    nom: Panneaux solaires
    puissance-kw: 300
```

La conversion vers l'énumération `NiveauAlerte` est faite automatiquement.

### `@Value` : lire un cadran à l'unité

Pour une valeur isolée, on peut injecter directement la propriété. Le `:` fournit une valeur par défaut si la
clé est absente.

```java
public SequenceAllumage(...,
                        @Value("${station.canal-communication:UHF-1}") String canalCommunication) {
    this.canalCommunication = canalCommunication;
}
```

Les sources d'énergie, elles, lisent leur nom et leur puissance depuis la configuration au lieu de les coder
en dur. Elles utilisent `@Property`, la petite sœur de `@Value` :

- `@Value` prend une expression `${…}`, qui peut porter une valeur par défaut et se mélanger à du texte ;
- `@Property` prend simplement le nom d'une clé. Pas de valeur par défaut : si la clé manque, le bean ne se
  construit pas.

```java
@Singleton
@Primary
public class ReacteurFusion implements SourceEnergie {

    public ReacteurFusion(@Property(name = "station.reacteur.nom") String nom,
                          @Property(name = "station.reacteur.puissance-kw") int puissanceKw) { ... }
}
```

### Environnements : le profil « mission »

Un fichier `application-mission.yml` ne s'applique que lorsque l'environnement `mission` est actif. Il surcharge
les valeurs par défaut sans dupliquer tout le fichier.

```yaml
# application-mission.yml
station:
  niveau-alerte: ORANGE
  sondes-au-decollage: 3

mission:
  nom: ORBIS-1
```

On active l'environnement via la variable `MICRONAUT_ENVIRONMENTS=mission` (ou la propriété système
`micronaut.environments`).

### Variables d'environnement : forcer un réglage depuis le pupitre

Toute propriété peut aussi venir d'une variable d'environnement, qui passe avant les fichiers YAML. Micronaut
fait la correspondance tout seul : `STATION_CANAL_COMMUNICATION` devient `station.canal-communication`.

```bash
STATION_CANAL_COMMUNICATION=VHF-2 java -jar ep02-tableau-de-bord/target/ep02-tableau-de-bord-1.0-SNAPSHOT.jar
```

```
INFO  f.e.s.n.SequenceAllumage - [1] Station AOT-1 — secteur Orbite basse terrestre — alerte VERT — canal VHF-2
```

### `@Requires` : un bean conditionnel

Le badge de mission n'a de sens qu'en mission. La factory qui le déclare est annotée `@Requires(env = "mission")` :
hors de cet environnement, le bean n'existe tout simplement pas dans le contexte.

```java
@Factory
@Requires(env = "mission")
public class BadgeDeMissionFactory {

    @Singleton
    BadgeDeMission badgeDeMission(@Property(name = "mission.nom") String nom) {
        return new BadgeDeMission(nom);
    }
}
```

Côté consommateur, on l'injecte en `Optional` pour rester compatible avec le démarrage par défaut :

```java
public SequenceAllumage(..., Optional<BadgeDeMission> badgeDeMission, ...) { ... }

badgeDeMission.ifPresent(badge -> etape("Mission : " + badge.nom()));
```

C'est la différence avec une propriété manquante : ici, ce n'est pas la valeur qui est absente, c'est le bean
lui-même qui n'est pas enregistré.

## Sous le capot

Le processeur d'annotations génère une `$Definition` pour chaque nouveau bean, configuration comprise :

```
target/classes/fr/eletutour/station/noyau/tableaudebord/
├── $BadgeDeMissionFactory$BadgeDeMission0$Definition.class
├── $BadgeDeMissionFactory$Definition.class
└── $StationProperties$Definition.class
```

Les clés de configuration y sont écrites en toutes lettres. Pas besoin de lire les noms des composants du record
par réflexion au démarrage :

```bash
javap -c -constants -cp ep02-tableau-de-bord/target/classes \
  'fr.eletutour.station.noyau.tableaudebord.$StationProperties$Definition' | grep -o 'String station\..*' | sort -u
```

```
String station.niveau-alerte
String station.nom
String station.secteur
String station.sondes-au-decollage
```

Même chose pour la condition : la définition de `BadgeDeMissionFactory` contient `env` et `mission`.
Ce qui reste pour l'exécution, c'est l'évaluation. L'environnement actif n'est connu qu'au démarrage, alors
Micronaut appelle `isEnabled(...)` sur la définition et écarte le bean si la condition échoue. Aucune classe
n'est parcourue pour trouver les `@Requires` : ils sont déjà dans les métadonnées précalculées.

## Architecture du module

```
ep02-tableau-de-bord/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/noyau
    │   │   ├── Application.java
    │   │   ├── SequenceAllumage.java
    │   │   ├── energie/        sources lues depuis la configuration (@Property)
    │   │   ├── exploration/    (inchangé, ép. 1)
    │   │   ├── horloge/        (inchangé, ép. 1)
    │   │   ├── survie/         (inchangé, ép. 1)
    │   │   └── tableaudebord/  StationProperties, NiveauAlerte, BadgeDeMission, BadgeDeMissionFactory
    │   └── resources/
    │       ├── application.yml
    │       ├── application-mission.yml
    │       └── logback.xml
    └── test/java/fr/eletutour/station/noyau
        ├── ... (tests ép. 1)
        └── tableaudebord/  StationPropertiesTest, BadgeDeMissionTest
```

## Et après ?

L'épisode 3 installe les circuits de dérivation : l'AOP à la compilation avec des intercepteurs `@Around`.
