# Épisode 11 : le Badge d'Équipage 🪪

![Couverture — Épisode 11 : le Badge d'Équipage](cover.jpg)

> *« Jusqu'ici, n'importe qui pouvait amarrer un vaisseau ou écrire dans le journal de bord. Désormais, on présente
> son badge au sas : un identifiant, un mot de passe, et des rôles. »*

Onzième module de la Station AOT-1. On repart de la mémoire tampon (ép. 10) et on ferme la station avec
**Micronaut Security** en authentification HTTP **Basic** : des règles `@Secured` par rôle, un fournisseur
d'authentification qui lit l'équipage en base, et des mots de passe rangés sous forme d'empreinte PBKDF2.

## Concept : les badges

| Élément de la station | Équivalent technique |
|---|---|
| Le badge | identifiant et mot de passe, en en-tête `Authorization: Basic …` |
| Le lecteur de badge | `LecteurDeBadge`, un `HttpRequestExecutorAuthenticationProvider` |
| Le registre de l'équipage | table `membre_equipage` (migration `V2__equipage.sql`), `RegistreEquipage` |
| Les rôles | `EQUIPAGE` pour tous, `OFFICIER_DE_QUAI` pour ouvrir le sas |
| Les portes | `@Secured` sur les contrôleurs, `intercept-url-map` pour le manuel de bord |
| Le canal radio (port) | `micronaut.server.port: 8211` |

Qui peut faire quoi :

| Route | Règle |
|---|---|
| `GET /station/etat`, `/baie/**`, `/voisinage/**`, `/swagger/**`, `/swagger-ui/**` | ouvert à tous |
| `GET /sas/amarrages`, `GET /equipage/badge` | tout badge valide |
| `POST /sas/amarrages`, `DELETE /sas/amarrages/{immatriculation}` | `OFFICIER_DE_QUAI` |
| `GET` et `POST /archives/journal` | `EQUIPAGE` |

Deux membres de démonstration sont créés par la migration : `vega` / `orbite-basse-1` (officière de quai) et
`lyra` / `anneaux-de-saturne` (équipage).

## Présenter son badge

```bash
./mvnw -pl ep11-badge-equipage mn:run      # Docker requis : PostgreSQL par Test Resources (ép. 9)
```

Sans badge, le sas demande de s'identifier :

```bash
curl -i http://localhost:8211/sas/amarrages
```

```
HTTP/1.1 401 Unauthorized
WWW-Authenticate: Basic charset="UTF-8", realm="station-aot1"

{"type":"about:blank","status":401}
```

Le `realm` est le nom de l'application (`micronaut.application.name`). Avec un badge :

```bash
curl -u lyra:anneaux-de-saturne http://localhost:8211/equipage/badge
```

```json
{"identifiant":"lyra","roles":["EQUIPAGE"]}
```

Lyra n'est pas officière de quai : elle ne peut pas amarrer un vaisseau.

```bash
curl -i -u lyra:anneaux-de-saturne -H 'Content-Type: application/json' \
  -d '{"immatriculation":"VEG-1042","nomVaisseau":"Cargo Vega","equipage":4,"derniereDesinfection":"2026-12-12"}' \
  http://localhost:8211/sas/amarrages
```

```
HTTP/1.1 403 Forbidden

{"type":"about:blank","status":403}
```

La même demande avec `-u vega:orbite-basse-1` répond `201`.

Par le jar, avec une vraie base (voir l'ép. 9), et les tests :

```bash
./mvnw -pl ep11-badge-equipage -am package -DskipTests
./mvnw -pl ep11-badge-equipage -am test
```

## Les concepts, un par un

### Fermé par défaut

Ajouter `micronaut-security` suffit à fermer **toutes** les routes. Avant la moindre annotation, le test
`lEtatDeLaStationResteOuvertATous` a échoué : `GET /station/etat` répondait 401. Une route sans règle est refusée.
On ouvre donc explicitement ce qui doit l'être :

```java
@Secured(SecurityRule.IS_ANONYMOUS)
@Controller("/station")
public class StationController { ... }
```

Les fichiers statiques du manuel de bord (ép. 6) n'ont pas de contrôleur à annoter. Leur règle se déclare en
configuration :

```yaml
micronaut:
  security:
    intercept-url-map:
      - pattern: /swagger/**
        access:
          - isAnonymous()
      - pattern: /swagger-ui/**
        access:
          - isAnonymous()
```

### Des règles par rôle

```java
@Secured(SecurityRule.IS_AUTHENTICATED)
@Controller("/sas/amarrages")
public class AmarrageController {

    @Secured(Roles.OFFICIER_DE_QUAI)
    @Post
    public Amarrage amarrer(@Body @Valid DemandeAmarrage demande) { ... }
```

La règle de la méthode remplace celle de la classe. Un badge sans le rôle requis reçoit 403, une requête sans badge
(ou avec un mauvais mot de passe) reçoit 401. Le processeur `micronaut-security-annotations` prépare ces règles à
la compilation.

Le contrôleur reçoit l'identité vérifiée en paramètre :

```java
@Get("/badge")
public Badge badge(Authentication authentication) {
    return new Badge(authentication.getName(), authentication.getRoles().stream().sorted().toList());
}
```

### Le lecteur de badge : d'abord en mémoire, puis en base

La première version tenait l'équipage dans une `Map`, mots de passe compris. Elle a fait passer tous les tests de
sécurité, sauf un : `lesMotsDePasseNeSontPasStockesEnClair`. L'équipage est donc passé en base, dans la table
`membre_equipage`, avec l'empreinte du mot de passe au lieu du mot de passe :

```java
@Singleton
public class LecteurDeBadge<B> implements HttpRequestExecutorAuthenticationProvider<B> {

    @Override
    public AuthenticationResponse authenticate(@Nullable HttpRequest<B> requete,
                                               AuthenticationRequest<String, String> badge) {
        Optional<MembreEquipage> membre = registre.findById(badge.getIdentity());
        if (membre.isEmpty()) {
            empreintes.correspond(badge.getSecret(), empreinteLeurre);
            return AuthenticationResponse.failure(AuthenticationFailureReason.USER_NOT_FOUND);
        }
        if (!empreintes.correspond(badge.getSecret(), membre.get().empreinte())) {
            return AuthenticationResponse.failure(AuthenticationFailureReason.CREDENTIALS_DO_NOT_MATCH);
        }
        return AuthenticationResponse.success(membre.get().identifiant(), membre.get().listeRoles());
    }
}
```

- **La variante `Executor`.** Le fournisseur lit la base, ce qui est bloquant. `HttpRequestExecutorAuthenticationProvider`
  s'exécute sur le pool `blocking`, pas sur la boucle d'événements de Netty (même raison qu'à l'ép. 7). En
  Micronaut Security 5, l'ancienne interface `io.micronaut.security.authentication.AuthenticationProvider` n'existe
  plus. On choisit entre les variantes bloquante, `Executor` et réactive du paquet `provider`.
- **Le leurre.** Pour un identifiant inconnu, le lecteur calcule quand même une empreinte. Sans cela, il
  répondrait bien plus vite qu'avec un vrai membre, et la durée de la réponse dirait quels identifiants existent.
  Mesuré sur le jar : 83 ms pour `vega` avec le bon mot de passe, 83 ms avec un mauvais, 82 ms pour un inconnu.

### Les empreintes : PBKDF2 du JDK

`Empreintes` utilise `PBKDF2WithHmacSHA256`, fourni par le JDK : aucune dépendance de plus. 600 000 itérations
(recommandation OWASP pour PBKDF2-HMAC-SHA256), un sel aléatoire de 16 octets, et une comparaison en temps constant
(`MessageDigest.isEqual`). Le nombre d'itérations est rangé dans l'empreinte :

```
pbkdf2-sha256$600000$43ViC2OSuCjTv/QdgAyTFg==$HjkTWp4x7Xwdo8UaPhlNBrVxij8Xc1O0e3yC32XAVcQ=
```

### Le prix de Basic

Basic envoie l'identifiant et le mot de passe à **chaque** requête, et la station recalcule l'empreinte à chaque
fois. Sur le jar, une route ouverte répond en 2,5 ms, une route protégée en 83 ms environ : presque tout ce temps
est passé dans PBKDF2. Basic impose aussi HTTPS, puisque le mot de passe circule à chaque appel (en Base64, pas
chiffré). L'ép. 12 remplacera ce badge par un jeton JWT : on présente son mot de passe une fois, et on reçoit un
jeton signé, vérifié sans calcul coûteux.

### Le manuel de bord connaît le badge

La spécification OpenAPI (ép. 6) déclare le schéma de sécurité, et chaque route protégée y fait référence :

```java
@SecurityScheme(name = "badge", type = SecuritySchemeType.HTTP, scheme = "basic",
        description = "Badge d'équipage : identifiant et mot de passe, en authentification HTTP Basic.")
@OpenAPIDefinition(...)
public class Application { ... }
```

```java
@Secured(SecurityRule.IS_AUTHENTICATED)
@SecurityRequirement(name = "badge")
@Controller("/sas/amarrages")
public class AmarrageController {

    @Secured(Roles.OFFICIER_DE_QUAI)
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    @ApiResponse(responseCode = "403", description = "Badge valide, mais sans le rôle requis")
    @Post
    ...
```

Le processeur ne déduit rien de `@Secured` dans cette configuration : sans ces annotations, la spécification ne
contenait ni schéma, ni exigence, ni réponse 401/403. `ManuelDeBordTest` vérifie le schéma, l'exigence `badge` et
le 401 sur chaque route protégée, le 403 là où un rôle est exigé, et l'absence d'exigence sur les routes ouvertes.

## Les tests

| Test | Ce qu'il montre |
|---|---|
| `BadgeEquipageTest` (10) | routes ouvertes, 401 avec `WWW-Authenticate: Basic`, mauvais mot de passe, inconnu, 403 par rôle, badge lu, journal réservé, manuel ouvert, empreinte en base |
| `EmpreintesTest` (4) | bon et mauvais mot de passe, sel aléatoire, empreinte mal formée |
| `ManuelDeBordTest` (+3) | schéma `badge`, exigences et réponses 401/403 dans la spécification |

Les tests hérités qui appellent le sas ou le journal présentent le badge de Vega (`Badges.vega(...)`).

Contrôle par mutation : sans `@Secured(Roles.OFFICIER_DE_QUAI)` sur `POST /sas/amarrages`,
`seuleUneOfficiereDeQuaiAmarre` échoue (`expected: <FORBIDDEN> but was: <CREATED>`).

## Architecture du module

```
ep11-badge-equipage/
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── badge/                          (nouveau)
    │   │   │   ├── LecteurDeBadge              (fournisseur d'authentification)
    │   │   │   ├── Empreintes                  (PBKDF2)
    │   │   │   ├── MembreEquipage, RegistreEquipage
    │   │   │   ├── Roles
    │   │   │   └── BadgeController, Badge      (/equipage/badge)
    │   │   ├── Application                     (+ @SecurityScheme)
    │   │   └── sas/, archives/, communication/, voisinage/  (+ @Secured, @SecurityRequirement)
    │   └── resources/
    │       ├── application.yml                 (port 8211, intercept-url-map)
    │       └── db/migration/V2__equipage.sql
    └── test/java/fr/eletutour/station/badge/
        ├── Badges                              (identifiants de démonstration)
        ├── BadgeEquipageTest
        └── EmpreintesTest
```

## Et après ?

Basic recalcule l'empreinte du mot de passe à chaque requête : 83 ms par porte franchie. L'épisode 12 échange le mot
de passe contre un jeton JWT signé sur `/login`, avec des jetons de rafraîchissement révocables.
