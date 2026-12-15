# Épisode 1 : le Noyau Central 🛰️

![Couverture — Épisode 1 : le Noyau Central](cover.jpg)

> *« En cale sèche, avant le premier lancement, chaque câble est déjà tiré et chaque branchement déjà vérifié.
> Le jour de l'allumage, on ne cherche plus rien : on met sous tension. »*

Premier module de la Station AOT-1. On y pose le noyau, sans serveur HTTP ni base de données, pour se concentrer
sur une seule idée : **Micronaut construit ses beans à la compilation**. Un processeur d'annotations lit les
`@Singleton`, `@Inject` ou `@Factory` pendant `javac` et génère des classes `$Definition`. Au démarrage, Micronaut
charge ces classes : pas de scan du classpath, pas de réflexion, pas de proxy dynamique.

## Concept : la cale sèche

| Élément de la station | Équivalent technique |
|---|---|
| Le plan de câblage, tiré en cale sèche | Les classes `$Definition` générées par `micronaut-inject-java` |
| `SourceEnergie` | Une interface avec deux implémentations |
| Le réacteur à fusion, source par défaut | `@Singleton @Primary` |
| Les panneaux solaires, source de secours | `@Singleton @Named("secours")`, demandée avec un qualifieur |
| Le support de vie, unique pour toute la station | `@Singleton`, `@PostConstruct`, `@PreDestroy` |
| Les sondes, une nouvelle à chaque lancement | `@Prototype` et `Provider<Sonde>` |
| L'horloge de bord, une classe du JDK | `@Factory` qui fournit un `java.time.Clock` |
| La séquence d'allumage | `@EventListener` sur `StartupEvent` |

## Lancer la station

Depuis la racine du projet :

```bash
./mvnw -pl ep01-noyau-central mn:run
```

```
INFO  f.e.s.n.s.SupportVie - Support de vie sous tension, alimenté par : Réacteur à fusion
INFO  f.e.s.n.SequenceAllumage - [1] Horloge de bord synchronisée : 2026-12-14T10:30:07.121209Z
INFO  f.e.s.n.SequenceAllumage - [2] Énergie : Réacteur à fusion (5000 kW), secours : Panneaux solaires (300 kW)
INFO  f.e.s.n.SequenceAllumage - [3] Support de vie : actif
INFO  f.e.s.n.SequenceAllumage - [4] Sondes lancées : 49556b56-…, 8c704835-…
INFO  i.m.r.Micronaut - No embedded container found. Running as CLI application
INFO  f.e.s.n.s.SupportVie - Support de vie en veille
```

Il n'y a pas de serveur HTTP dans cet épisode, donc pas de port : l'application démarre, s'allume et s'arrête.
`mn:run` reste ensuite ouvert pour surveiller les sources et relancer la station à chaque modification
(`Ctrl+C` pour quitter).

Pour lancer les tests :

```bash
./mvnw -pl ep01-noyau-central test
```

## Les concepts, un par un

### `@Singleton` et `@Primary` : une source par défaut

Deux beans implémentent `SourceEnergie`. Sans indication, l'injection serait ambiguë (`NonUniqueBeanException`).
`@Primary` désigne celle qui gagne quand personne ne précise rien.

```java
@Singleton
@Primary
public class ReacteurFusion implements SourceEnergie { ... }
```

### `@Named` : demander la source de secours

```java
@Singleton
@Named("secours")
public class PanneauxSolaires implements SourceEnergie { ... }

// Côté consommateur :
public SequenceAllumage(SourceEnergie sourcePrincipale,
                        @Named("secours") SourceEnergie sourceSecours, ...) { ... }
```

### Cycle de vie : `@PostConstruct` et `@PreDestroy`

Le support de vie reçoit sa source d'énergie par le constructeur, puis Micronaut appelle `miseSousTension()`.
À la fermeture du contexte, il appelle `miseEnVeille()`.

Aucun `@Inject` sur le constructeur : quand une classe n'en a qu'un seul, Micronaut l'utilise d'office.
L'annotation ne devient nécessaire que pour choisir entre plusieurs constructeurs, ou pour injecter un champ
(comme dans les tests).

```java
@Singleton
public class SupportVie {

    public SupportVie(SourceEnergie source) { ... }

    @PostConstruct
    void miseSousTension() { ... }

    @PreDestroy
    void miseEnVeille() { ... }
}
```

En application ligne de commande, rien ne ferme le contexte automatiquement : c'est `Application` qui le fait, avec
un `try-with-resources`. Sans lui, le `@PreDestroy` ne serait jamais appelé.

```java
try (ApplicationContext station = Micronaut.run(Application.class, args)) {
    // La séquence d'allumage s'est exécutée sur StartupEvent.
}
```

### `@Prototype` : une nouvelle sonde à chaque fois

Un `@Singleton` est construit une fois. Un `@Prototype` est construit **à chaque injection**. Pour en obtenir
plusieurs depuis un même bean, on injecte un `Provider<Sonde>` : chaque `get()` lance une nouvelle sonde.

```java
@Prototype
public class Sonde {
    private final UUID identifiant = UUID.randomUUID();
}
```

### `@Factory` : un bean pour une classe qu'on ne peut pas annoter

`java.time.Clock` vient du JDK : impossible d'y poser `@Singleton`. Une factory déclare le bean à sa place.

```java
@Factory
public class HorlogeFactory {

    @Singleton
    Clock horlogeStation() {
        return Clock.systemUTC();
    }
}
```

### `@EventListener` : la séquence d'allumage

`SequenceAllumage` écoute `StartupEvent`, publié une fois le contexte prêt, et déroule les étapes dans l'ordre.

## Sous le capot

### Le processeur d'annotations

Tout part de `micronaut-inject-java`, un processeur d'annotations branché sur `javac`. Le module ne le déclare
pas : il hérite de `micronaut-parent`, qui le configure déjà dans le `maven-compiler-plugin` :

```xml
<!-- io.micronaut.platform:micronaut-parent:5.2.10 -->
<annotationProcessorPaths combine.children="append">
    <path>
        <groupId>io.micronaut</groupId>
        <artifactId>micronaut-inject-java</artifactId>
        <version>${micronaut.core.version}</version>
    </path>
</annotationProcessorPaths>
```

`combine.children="append"` permet aux modules d'ajouter leurs propres processeurs (Serde, Data, validation…)
sans écraser celui-ci : on s'en servira dès l'épisode 4, avec Micronaut Serde.

### Les classes générées

Après `./mvnw -pl ep01-noyau-central compile`, à côté de chaque classe annotée, on trouve sa définition :

```bash
ls ep01-noyau-central/target/classes/fr/eletutour/station/noyau/energie/
```

```
$PanneauxSolaires$Definition.class
$ReacteurFusion$Definition.class
PanneauxSolaires.class
ReacteurFusion.class
SourceEnergie.class
```

`javap` montre ce qu'elles contiennent :

```bash
javap -p -cp ep01-noyau-central/target/classes 'fr.eletutour.station.noyau.survie.$SupportVie$Definition'
```

```
public class ...$SupportVie$Definition
    extends io.micronaut.context.AbstractInitializableBeanDefinitionAndReference<...SupportVie>
    implements io.micronaut.inject.InitializingBeanDefinition, io.micronaut.inject.DisposableBeanDefinition {
  public static final io.micronaut.core.annotation.AnnotationMetadata $ANNOTATION_METADATA;
  private static final ...$MethodOrFieldReference $CONSTRUCTOR;
  private static final ...$MethodReference[] $INJECTION_METHODS;
  public java.lang.Object instantiate(...);
  public java.lang.Object initialize(...);
  public java.lang.Object dispose(...);
  ...
}
```

Tout est déjà là : les métadonnées d'annotations, le constructeur à appeler et ses arguments, les méthodes
`@PostConstruct` (`initialize`) et `@PreDestroy` (`dispose`). Au démarrage, Micronaut n'a plus qu'à instancier.
La liste des définitions est indexée dans `META-INF/micronaut/io.micronaut.inject.BeanDefinitionReference`.

Le test [`DefinitionsGenereesTest`](src/test/java/fr/eletutour/station/noyau/DefinitionsGenereesTest.java) le
vérifie : les classes `$Definition` existent et le contexte connaît les deux sources d'énergie.

### L'expérience : retirer le processeur

On compile les mêmes sources avec `-proc:none` (processeurs désactivés), puis on lance la station :

```
 __  __ _                                  _
|  \/  (_) ___ _ __ ___  _ __   __ _ _   _| |_
...
INFO  i.m.r.Micronaut - No embedded container found. Running as CLI application
```

Aucune erreur, et aucune étape d'allumage : sans classes `$Definition`, Micronaut ne voit **aucun bean**. Il ne
va pas les chercher par réflexion, puisque tout devait être préparé à la compilation. C'est le point à retenir
quand un bean « disparaît » : vérifier d'abord que le processeur a tourné.

## Architecture du module

```
ep01-noyau-central/
├── pom.xml
└── src
    ├── main
    │   ├── java/fr/eletutour/station/noyau
    │   │   ├── Application.java
    │   │   ├── SequenceAllumage.java
    │   │   ├── energie/      SourceEnergie, ReacteurFusion, PanneauxSolaires
    │   │   ├── exploration/  Sonde
    │   │   ├── horloge/      HorlogeFactory
    │   │   └── survie/       SupportVie
    │   └── resources/logback.xml
    └── test/java/fr/eletutour/station/noyau
        ├── DefinitionsGenereesTest.java
        ├── SequenceAllumageTest.java
        ├── energie/      SourceEnergieTest
        ├── exploration/  SondeTest
        ├── horloge/      HorlogeFactoryTest
        └── survie/       SupportVieTest
```

## Et après ?

L'épisode 2 règle le tableau de bord : configuration, environnements et beans conditionnels (`@Requires`).
