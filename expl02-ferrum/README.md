# Exploration 2 : Ferrum, l'avant-poste minier ⛏️

![Couverture — Exploration 2 : Ferrum, l'avant-poste minier](cover.jpg)

> *« Les mineurs de Ferrum n'ont pas de client JSON. Ils ont un vieux terminal, un navigateur, et un formulaire. »*

Deuxième exploration de la Station AOT-1. Elle part des archives cryogéniques (**ép. 9**) et affiche l'état d'une
mine en **HTML rendu côté serveur**, avec **Micronaut Views** et le moteur **JStachio** : des templates Mustache
vérifiés et compilés en Java par un processeur d'annotations. Un formulaire permet de déclarer une extraction.

## Concept : le poste d'extraction

| Élément de Ferrum | Équivalent technique |
|---|---|
| Un filon | `Filon`, un record `@MappedEntity` (réserve, tonnes extraites) |
| Le registre de la mine | `FilonRepository`, avec une extraction en une seule requête `UPDATE ... WHERE` |
| L'écran du terminal | `views/mine.mustache` |
| Ce que l'écran affiche | `TableauDeLaMine`, un record `@JStache` |
| Le terminal | `TerminalDeLaMine`, un contrôleur `text/html` sur `/mine` |
| Les filons | `db/migration/V2__mine_ferrum.sql` : 3 filons |
| Le canal radio (port) | `micronaut.server.port: 8302` |

## Lancer l'exploration

Docker doit tourner (Test Resources démarre PostgreSQL) :

```bash
./mvnw -pl expl02-ferrum mn:run
```

Puis ouvrir http://localhost:8302/mine.

![La page /mine au démarrage : trois filons, leur jauge d'épuisement et le formulaire](captures/mine.png)

## Les concepts, un par un

### Un template vérifié à la compilation

Le contrôleur rend un record. L'annotation `@JStache` le relie à son template :

```java
@JStache(path = "views/mine.mustache")
public record TableauDeLaMine(List<LigneFilon> filons, String tonnes, List<String> erreurs) { ... }
```

Le processeur `jstachio-apt` lit le template pendant la compilation, vérifie chaque `{{variable}}` contre le record,
et génère `TableauDeLaMineRenderer`, une classe Java qui écrit le HTML. Une faute de frappe ne passe pas :

```
TableauDeLaMine.java:[17,8] views/mine.mustache:27: error: Variable not found.
```

Attention : le processeur ne tourne que quand le compilateur recompile le record. Une modification **du template
seul** n'est pas vue par une compilation incrémentale (le renderer précédent est gardé, la faute passe). Il faut
un `clean`, ou toucher le record.

### Rendre du HTML

Le contrôleur produit `text/html`. Micronaut Views (module JStachio) choisit l'écrivain qui sait rendre un type
`@JStache` ; le contrôleur ne manipule ni template ni moteur. Le contenu inséré dans la page est échappé : une saisie
`<script>alert(1)</script>` devient `&lt;script&gt;alert(1)&lt;/script&gt;`, et l'apostrophe d'un message `&#x27;`.
Le navigateur affiche donc la balise comme du texte, dans le message d'erreur comme dans le champ :

![Une saisie <script> affichée comme du texte, sans être exécutée](captures/saisie-echappee.png)

### Le formulaire

```
POST /mine/extractions   (application/x-www-form-urlencoded : filon, tonnes)
```

- **Accepté** : redirection **303 See Other** vers `/mine`. Le navigateur recharge la page en GET ; un
  rafraîchissement ne renvoie pas le formulaire (Post/Redirect/Get).
- **Refusé** : statut **422**, et la même page en HTML avec la liste des erreurs et la saisie conservée. Un mineur
  devant son navigateur ne lirait pas une réponse problem+json : la validation est faite dans le contrôleur, avec des
  messages pour lui (filon inconnu, tonnage illisible, nul ou négatif, réserve insuffisante).

Après une extraction acceptée de 6 t sur la Veine Rouille (37 t extraites sur 40), une déclaration de 10 t est
refusée. La page revient avec l'erreur, le filon toujours sélectionné et les 10 t encore dans le champ :

![Extraction refusée : le filon Veine Rouille n'a plus que 3 t](captures/reserve-insuffisante.png)

La réserve est vérifiée dans la requête SQL elle-même :

```sql
UPDATE filon SET extrait_tonnes = extrait_tonnes + :tonnes
WHERE id = :id AND extrait_tonnes + :tonnes <= reserve_tonnes
```

Deux déclarations simultanées ne peuvent pas vider le filon deux fois. Le contrôleur est en `@ExecuteOn(BLOCKING)` :
il fait du JDBC (voir l'exploration Orbis pour ce qui arrive sinon).

## Les tests

`TerminalDeLaMineTest` (6 tests) envoie de vrais formulaires et lit le HTML : page, redirection 303 et compteur mis à
jour, réserve insuffisante (422, saisie conservée), tonnage illisible sans injection de HTML, tonnage nul, filon
inconnu. Le client de test ne suit pas les redirections (`micronaut.http.client.follow-redirects: false`). Avec les
67 tests hérités de l'ép. 9, 73 au total.

Ferrum n'a pas été essayé en image native.

## Architecture du module

```
expl02-ferrum/
└── src
    ├── main
    │   ├── java/fr/eletutour/station/ferrum/
    │   │   ├── Filon, FilonRepository
    │   │   ├── TableauDeLaMine            (modèle @JStache)
    │   │   └── TerminalDeLaMine           (contrôleur text/html)
    │   └── resources/
    │       ├── views/mine.mustache
    │       └── db/migration/V2__mine_ferrum.sql
    └── test/java/fr/eletutour/station/ferrum/TerminalDeLaMineTest
```

Le reste du module est la station de l'ép. 9, inchangée, sur le port 8302.
