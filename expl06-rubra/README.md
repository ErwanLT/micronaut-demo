# Exploration 6 : Rubra, la planète rouge 🔴

![Couverture — Exploration 6 : Rubra, la planète rouge](cover.jpg)

> *« Sur Rubra, pas de tour de contrôle ni d'antenne HTTP. Un terminal, un rover, et des ordres tapés au clavier. »*

Sixième exploration de la Station AOT-1. Elle part du noyau central (**ép. 1**), sans serveur HTTP, et en fait une
**application en ligne de commande** avec **Micronaut Picocli** : commandes et sous-commandes Picocli construites
par Micronaut, avec injection, configuration YAML et codes de sortie.

## Concept : le terminal du rover

| Élément de Rubra | Équivalent technique |
|---|---|
| Le terminal | `Rubra`, la commande racine `@Command(name = "rubra")` |
| Piloter le rover | `PiloterCommande`, sous-commande `piloter`, un `Callable<Integer>` |
| Afficher la carte | `CarteCommande`, sous-commande `carte` |
| La carte du secteur | `CarteDeRubra`, un record `@ConfigurationProperties("rubra.carte")` |
| Une position `x,y`, une suite d'ordres `AADA` | `Position` et `Ordres`, avec leur `ITypeConverter` Picocli |
| Le compte rendu aux scripts | le code de sortie : 0, 2 (usage) ou 3 (obstacle) |

Dépendances ajoutées : `micronaut-picocli` et `snakeyaml` (l'ép. 1 n'avait pas de configuration).

## Lancer l'exploration

```bash
./mvnw -pl expl06-rubra package
```

```bash
java -jar expl06-rubra/target/expl06-rubra-1.0-SNAPSHOT.jar carte
```

Sorties réelles, avec le code de sortie entre crochets :

```
$ rubra carte
.....
....#
..#..
.....
B....
[code 0]

$ rubra piloter --depart 0,0 --cap N AADA
Rover en (1,2), cap E
[code 0]

$ rubra piloter --depart 2,0 AAAA
rocher en (2,2), arrêt en (2,1), cap N
[code 3]

$ rubra piloter AXA
Invalid value for positional parameter at index 0 (ORDRES): ordre inconnu « X » : A, R, G ou D
Usage: rubra piloter [-hV] [--cap=<cap>] [--depart=<depart>] ORDRES
...
[code 2]
```

`A` avance, `R` recule, `G` et `D` tournent sur place. La carte a le nord en haut, `B` pour la base en (0,0) et `#`
pour un rocher.

## Les concepts, un par un

### Des commandes qui sont des beans

`main` ne fait qu'une chose :

```java
System.exit(PicocliRunner.execute(Rubra.class, args));
```

`PicocliRunner` démarre un contexte Micronaut (environnement `cli`), demande à Picocli d'exécuter la commande, ferme
le contexte et rend le code de sortie. Picocli instancie les commandes par une `MicronautFactory`, qui les demande
au contexte : elles reçoivent la carte par leur constructeur.

**Piège vérifié** : une classe annotée seulement `@Command` n'est pas un bean. Sans `@Inject` sur son constructeur,
aucune `$Definition` n'est générée, la `MicronautFactory` se rabat sur la fabrique de Picocli, qui cherche un
constructeur sans argument :

```
Cannot instantiate fr.eletutour.station.rubra.PiloterCommande: the class has no constructor
```

### Les erreurs de saisie

Une position mal écrite ou un ordre inconnu sont refusés à la **conversion**, avant que la commande ne s'exécute :
`Position.Convertisseur` et `Ordres.Convertisseur` lèvent une `TypeConversionException`. Picocli affiche le message,
l'usage de la sous-commande, et rend le code 2. Un départ sur un rocher, que seule la carte permet de juger, est
refusé dans `call()` par une `ParameterException`, avec le même résultat.

### Les codes de sortie

`piloter` est un `Callable<Integer>` : l'entier rendu devient le code de sortie du processus. 0 et 2 sont ceux de
Picocli ; 3 (`CodesDeSortie.OBSTACLE`) signale que le rover s'est arrêté devant un rocher ou le bord de la carte. Un
script peut donc enchaîner `rubra piloter ... && suite`.

### La carte vient de la configuration

```yaml
rubra:
  carte:
    largeur: 5
    hauteur: 5
    rochers:
      - 2,2
      - 4,3
```

Une autre mission se lance avec un autre fichier, sans recompiler :
`MICRONAUT_CONFIG_FILES=mission2.yml java -jar ... carte`.

**Piège vérifié** : sans `snakeyaml` sur le classpath, `application.yml` est ignoré sans avertissement, et la
création de `CarteDeRubra` échoue : `Failed to inject value for parameter [largeur]`.

### La sortie standard appartient aux commandes

Le noyau de l'ép. 1 est toujours là et s'allume à chaque commande. Ses journaux INFO ne doivent pas se mêler à la
sortie de `carte` : `logback.xml` les envoie sur la sortie d'erreur, à partir de WARN.

### Démarrage

`rubra carte` en JVM (Java 25, jar exécutable) : entre 0,31 et 0,40 s mesurées sur cinq lancements avec
`/usr/bin/time`, contexte Micronaut compris. Rubra n'a pas été essayé en image native, la cible habituelle d'un
outil en ligne de commande.

## Les tests

`CommandesRubraTest` (9 tests) exécute les commandes comme en ligne de commande, avec la `MicronautFactory` et la
sortie capturée : trajet, rocher, bord de carte, ordre inconnu, position mal écrite, départ sur un rocher, carte lue
dans la configuration, aide des sous-commandes, commande racine seule. Chaque test démarre son propre contexte.

Vérifié par mutation : sans le test des rochers dans `piloter`, le test du rocher échoue. Avec les 10 tests hérités
de l'ép. 1, 19 au total.

## Architecture du module

```
expl06-rubra/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/
    │   │   ├── noyau/Application            (PicocliRunner.execute)
    │   │   └── rubra/
    │   │       ├── Rubra, PiloterCommande, CarteCommande
    │   │       ├── CarteDeRubra             (@ConfigurationProperties)
    │   │       ├── Position, Cap, Ordres    (convertisseurs Picocli)
    │   │       └── CodesDeSortie
    │   └── resources/application.yml, logback.xml
    └── test/java/fr/eletutour/station/rubra/CommandesRubraTest
```

Le reste du module est le noyau de l'ép. 1, inchangé.
