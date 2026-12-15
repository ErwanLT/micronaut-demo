# Épisode 3 : les Circuits de Dérivation 🔀

![Couverture — Épisode 3 : les Circuits de Dérivation](cover.jpg)

> *« Sur une vraie station, on ne coupe pas un câble pour mesurer le courant : on pose une dérivation.
> Le signal passe, et au passage on le lit, on le chronomètre, on le protège. »*

Troisième module de la Station AOT-1. On repart du tableau de bord (ép. 2) et on ajoute l'**AOP à la
compilation** : intercepter un appel de méthode sans proxy dynamique, sans réflexion au runtime.

## Concept : la dérivation

| Élément de la station | Équivalent technique |
|---|---|
| La dérivation posée sur un câble | L'annotation `@Derivation` méta-annotée `@Around` |
| Le boîtier qui lit le signal | `JournalDeBordDerivation`, un `MethodInterceptor` |
| Le câble recâblé en usine | La sous-classe `$Intercepted` générée à la compilation |
| Le journal de bord des mesures | La liste des appels interceptés |

## Lancer la station

Depuis la racine du projet :

```bash
./mvnw -pl ep03-circuits-derivation mn:run
```

On voit dans les logs les dérivations autour des appels. La première arrive avant même la séquence
d'allumage : le `@PostConstruct` du support de vie lit le nom du réacteur, et cette lecture passe déjà par la
dérivation.

```
INFO  f.e.s.n.d.JournalDeBordDerivation - Dérivation avant -> ReacteurFusion.nom
INFO  f.e.s.n.d.JournalDeBordDerivation - Dérivation retour <- ReacteurFusion.nom=Réacteur à fusion
INFO  f.e.s.n.d.JournalDeBordDerivation - Dérivation après -- ReacteurFusion.nom
INFO  f.e.s.n.s.SupportVie - Support de vie sous tension, alimenté par : Réacteur à fusion
INFO  f.e.s.n.d.JournalDeBordDerivation - Dérivation avant -> SequenceAllumage.onStartup
INFO  f.e.s.n.SequenceAllumage - [1] Station AOT-1 — secteur Orbite basse terrestre — alerte VERT — canal UHF-1
...
INFO  f.e.s.n.d.JournalDeBordDerivation - Dérivation retour <- SequenceAllumage.onStartup
INFO  f.e.s.n.d.JournalDeBordDerivation - Dérivation après -- SequenceAllumage.onStartup
```

`onStartup` englobe toutes les autres dérivations : ses lignes « avant » et « après » encadrent la séquence.
C'est une méthode `void`, donc la ligne de retour n'affiche pas de valeur.

Comme aux épisodes précédents, `mn:run` reste ouvert après l'arrêt de la station (le plugin surveille les
sources). `Ctrl+C` pour en sortir, ou bien lancer le jar :

```bash
./mvnw -pl ep03-circuits-derivation package
java -jar ep03-circuits-derivation/target/ep03-circuits-derivation-1.0-SNAPSHOT.jar
```

Pour lancer les tests :

```bash
./mvnw -pl ep03-circuits-derivation test
```

## Les concepts, un par un

### Une annotation `@Around`

On déclare une annotation métier. `@Around` dit à Micronaut : « les appels vers les éléments annotés doivent
passer par un intercepteur ».

```java
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
@Around
public @interface Derivation {
}
```

### L'intercepteur (tous les cas de Spring AOP)

Micronaut n'a pas d'annotations séparées `@Before` / `@After` / `@AfterReturning` / `@AfterThrowing` :
tout se fait dans **un seul `@Around`**, autour de `context.proceed()`.

```java
@Singleton
@InterceptorBean(Derivation.class)
public class JournalDeBordDerivation implements MethodInterceptor<Object, Object> {

    @Override
    public Object intercept(MethodInvocationContext<Object, Object> context) {
        String circuit = context.getDeclaringType().getSimpleName() + "." + context.getMethodName();
        // BEFORE
        journal.add("BEFORE " + circuit);
        try {
            Object resultat = context.proceed();              // appel réel
            String retour = context.getReturnType().isVoid() ? circuit : circuit + "=" + resultat;
            journal.add("AFTER_RETURNING " + retour);
            return resultat;
        } catch (Throwable e) {
            journal.add("AFTER_THROWING " + circuit + "!" + e.getClass().getSimpleName()); // on peut aussi avaler/remplacer
            throw e;
        } finally {
            journal.add("AFTER " + circuit);                  // toujours exécuté
        }
    }
}
```

| Équivalent Spring AOP | Où le placer ici |
|---|---|
| `@Before` | avant `context.proceed()` |
| `@AfterReturning` | après `proceed()`, avec la valeur de retour |
| `@AfterThrowing` | dans le `catch` (relancer, ou remplacer l'exception/le retour) |
| `@After` | dans le `finally` |
| `@Around` | la méthode entière (vous décidez si/combien de fois appeler `proceed()`) |

Le `catch` porte sur `Throwable`, pas sur `RuntimeException` : une `Error`, ou une exception vérifiée que
Micronaut relance sans la déclarer, doit aussi passer par `AFTER_THROWING`. Le `throw e` compile quand même,
parce que `proceed()` ne déclare aucune exception vérifiée et que Java sait relancer précisément ce qui a été
attrapé.

`@InterceptorBean(Derivation.class)` lie l'intercepteur à notre annotation. À noter aussi :
`@Introduction` (implémenter une interface par interception) et `@AroundConstruct` (intercepter la
construction) existent, mais ce sont d'autres cas d'usage que le before/after.

### Appliquer la dérivation

On pose l'annotation sur les méthodes à intercepter (ici les lectures des sources d'énergie, et la séquence de
démarrage) :

```java
@Override
@Derivation
public String nom() {
    return nom;
}
```

Aucun changement côté appelant : `SequenceAllumage` injecte toujours une `SourceEnergie`.

## Sous le capot : pas de proxy dynamique

Spring AOP, le mécanisme par défaut derrière les `@Aspect`, `@Transactional` ou `@Cacheable` de Spring, crée un
proxy JDK ou CGLIB **au démarrage du contexte** : un objet distinct qui délègue au bean d'origine. (Spring sait aussi
tisser les aspects avec AspectJ, sans proxy, mais ce n'est pas le mode par défaut.) Micronaut génère à la place une
sous-classe à la **compilation**. Après compilation :

```bash
ls ep03-circuits-derivation/target/classes/fr/eletutour/station/noyau/energie/
```

On y trouve, à côté de `ReacteurFusion.class`, une classe
`$ReacteurFusion$Definition$Intercepted.class` (et les définitions associées). C'est cette sous-classe, générée
par `micronaut-inject-java`, qui enrobe l'appel et délègue à l'intercepteur.

La séquence d'allumage reçoit même deux classes interceptées. `SequenceAllumage` reçoit sa sous-classe
`$SequenceAllumage$Definition$Intercepted`. Comme `onStartup` est aussi un `@EventListener`, Micronaut génère
en plus un adaptateur d'écouteur, `SequenceAllumage$ApplicationEventListener$onStartup1$Intercepted`, qui
passe lui aussi par la dérivation.

### Les appels internes sont interceptés

C'est la différence la plus visible avec Spring AOP en mode proxy, son mode par défaut. Un proxy est un objet séparé qui enveloppe la
cible : quand la cible appelle une de ses propres méthodes (`this.ping()`), l'appel ne passe pas par le
proxy et l'aspect est ignoré. Ici, il n'y a qu'un objet, l'instance de la sous-classe générée. Elle redéfinit
`ping()`, donc l'appel interne passe par la redéfinition et par la dérivation.

```java
@Singleton
public class DiagnosticCircuit {

    @Derivation
    public String ping() { return "pong"; }

    /** Pas annotée : elle appelle ping() sur la même instance. */
    public String pingInterne() { return ping(); }
}
```

`diagnostic.pingInterne()` produit bien les trois lignes `BEFORE`, `AFTER_RETURNING` et `AFTER` de
`DiagnosticCircuit.ping` : c'est le test `unAppelInterneEstAussiIntercepte`.

`DiagnosticCircuit` est un banc de diagnostic qui n'existe que dans les tests (`src/test`). Il fait passer
dans la dérivation les cas que les vrais circuits ne produisent pas : une exception, une `Error`, une méthode
`void` et l'appel interne. Le processeur d'annotations tourne aussi sur les sources de test, donc il reçoit
sa sous-classe `$Intercepted` comme les autres.

### Ce que ça change

Le mécanisme est visible dans le bytecode et ne repose sur aucune réflexion au démarrage. Pour la compilation
native GraalVM, l'interception n'a donc besoin d'aucune configuration réflexive ni de déclaration de proxy. Ça ne
garantit pas que toute l'application compile en natif : une bibliothèque qui fait sa propre réflexion demandera
toujours sa configuration (ce sera le sujet de l'épisode 15). Le test `DerivationTest` le vérifie en s'assurant que le bean
injecté est bien une classe `...$Intercepted`.

## Architecture du module

```
ep03-circuits-derivation/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/noyau
    │   │   ├── Application.java
    │   │   ├── SequenceAllumage.java      (@Derivation sur onStartup)
    │   │   ├── derivation/                 Derivation, JournalDeBordDerivation
    │   │   ├── energie/                    (sources annotées @Derivation)
    │   │   ├── exploration/                (inchangé)
    │   │   ├── horloge/                    (inchangé)
    │   │   ├── survie/                     (inchangé)
    │   │   └── tableaudebord/              (inchangé)
    │   └── resources/                      application*.yml, logback.xml
    └── test/java/fr/eletutour/station/noyau
        ├── ... (tests ép. 1-2)
        └── derivation/  DerivationTest, DiagnosticCircuit (banc de diagnostic)
```

## Et après ?

L'épisode 4 ouvre le sas d'amarrage : un contrôleur HTTP et Micronaut Serde pour sérialiser sans réflexion.
