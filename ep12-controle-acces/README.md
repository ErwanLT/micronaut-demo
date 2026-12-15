# Épisode 12 : le Contrôle d'Accès 🎫

![Couverture — Épisode 12 : le Contrôle d'Accès](cover.jpg)

> *« Recalculer l'empreinte du mot de passe à chaque passage de porte coûtait 80 ms. Désormais, on présente son
> badge une fois au poste de contrôle, et on reçoit un laissez-passer signé, valable quinze minutes. »*

Douzième module de la Station AOT-1. On repart du badge d'équipage (ép. 11) et on remplace l'authentification Basic
par des **jetons JWT** : un endpoint `/login`, des jetons d'accès signés qui portent les rôles, et des jetons de
rafraîchissement gardés en base et révocables.

## Concept : le laissez-passer

| Élément de la station | Équivalent technique |
|---|---|
| Le poste de contrôle | `POST /login` (fourni par Micronaut Security) |
| Le laissez-passer | jeton d'accès JWT signé HS256, 15 minutes, rôles dans la claim `roles` |
| Le renouvellement | `POST /oauth/access_token` avec le jeton de rafraîchissement |
| Le registre des laissez-passer | table `jeton_rafraichissement` (migration V3), `ArchivisteDesJetons` |
| Rendre son badge | `POST /equipage/deconnexion` : révoque les jetons de rafraîchissement |
| Le canal radio (port) | `micronaut.server.port: 8212` |

Les règles `@Secured` de l'ép. 11 ne changent pas. Seule la façon de présenter son identité change.

## Passer le contrôle

```bash
./mvnw -pl ep12-controle-acces mn:run      # Docker requis : PostgreSQL par Test Resources (ép. 9)
```

```bash
curl -H 'Content-Type: application/json' -d '{"username":"lyra","password":"anneaux-de-saturne"}' \
  http://localhost:8212/login
```

```json
{"username":"lyra","roles":["EQUIPAGE"],"expires_in":900,
 "access_token":"eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJzdGF0aW9uLWFvdDEi…",
 "refresh_token":"eyJhbGciOiJIUzI1NiJ9.ODQyMDdhNDktN2FjNi00Y2Y1…","token_type":"Bearer"}
```

La charge du jeton d'accès, décodée :

```json
{"iss":"station-aot1","sub":"lyra","nbf":1797319245,"exp":1797320145,"iat":1797319245,"roles":["EQUIPAGE"]}
```

On présente ensuite le jeton :

```bash
curl -H "Authorization: Bearer $JETON" http://localhost:8212/sas/amarrages
```

Sans jeton :

```
HTTP/1.1 401 Unauthorized
WWW-Authenticate: Bearer realm="station-aot1"
```

Le mot de passe en Basic ne passe plus (`401`) : `micronaut.security.basic-auth.enabled: false`.

Renouveler, puis rendre son badge :

```bash
curl -H 'Content-Type: application/json' \
  -d "{\"grant_type\":\"refresh_token\",\"refresh_token\":\"$RAFRAICHISSEMENT\"}" \
  http://localhost:8212/oauth/access_token
curl -X POST -H "Authorization: Bearer $JETON" http://localhost:8212/equipage/deconnexion     # 204
```

Le même jeton de rafraîchissement est ensuite refusé :

```
HTTP/1.1 400 Bad Request

{"error_description":"jeton de rafraîchissement révoqué","error":"invalid_grant"}
```

Ce corps suit le format d'erreur d'OAuth 2.0 (RFC 6749, section 5.2), que les clients OAuth savent lire. C'est
Micronaut Security qui le produit, à partir de l'`OauthErrorResponseException` levée par la station.

## Les concepts, un par un

### La configuration

```yaml
micronaut:
  security:
    authentication: bearer
    basic-auth:
      enabled: false
    token:
      jwt:
        signatures:
          secret:
            generator:
              secret: demo-station-aot1-secret-de-signature-des-jetons-hs256
        generator:
          refresh-token:
            secret: demo-station-aot1-secret-des-jetons-de-rafraichissement
      generator:
        access-token:
          expiration: 900
```

`authentication: bearer` active `/login` et le rendu des jetons. Les deux secrets sont des valeurs de
démonstration : hors de la station, on les passe par variable d'environnement
(`MICRONAUT_SECURITY_TOKEN_JWT_SIGNATURES_SECRET_GENERATOR_SECRET`…). Attention au chemin du secret de
rafraîchissement : il est sous `token.jwt.generator`, pas sous `token.generator` comme l'expiration. Avec le mauvais
chemin, `/login` répond sans `refresh_token`, et sans erreur.

### Un jeton coûte moins cher qu'un mot de passe

`/login` passe par le même `LecteurDeBadge` qu'à l'ép. 11, donc par PBKDF2 : 139 ms mesurées sur le jar. Ensuite,
chaque requête vérifie une signature HMAC : **3 ms** sur une route protégée, contre 83 ms en Basic.

Contrepartie : un jeton signé se vérifie sans la base. On ne peut pas le révoquer avant son expiration. D'où une
durée courte (15 minutes) et un jeton de rafraîchissement, lui révocable.

### Le jeton de rafraîchissement

Micronaut Security n'expose `/oauth/access_token` que si l'application fournit un bean `RefreshTokenPersistence` :

```java
@Singleton
public class ArchivisteDesJetons implements RefreshTokenPersistence {

    @Override
    public void persistToken(RefreshTokenGeneratedEvent evenement) {
        jetons.save(new JetonRafraichissement(RegistreJetons.empreinte(evenement.getRefreshToken()),
                evenement.getAuthentication().getName(), false, Instant.now()));
    }

    @Override
    public Publisher<Authentication> getAuthentication(String jeton) {
        return Mono.fromCallable(() -> reconnaitre(jeton)).subscribeOn(bloquant);
    }
```

- **Ce qui est stocké.** Le jeton remis au client est un JWS signé dont la charge est un UUID. La persistance
  reçoit l'UUID ; on n'en garde que l'empreinte SHA-256. Pas de sel ni de PBKDF2 ici : un UUID aléatoire ne se
  devine pas comme un mot de passe.
- **L'API réactive.** `getAuthentication` renvoie un `Publisher`. La lecture JDBC est bloquante : elle part sur
  le pool `blocking` via `subscribeOn` (d'où la dépendance `micronaut-reactor`).
- **Les rôles relus.** Au renouvellement, les rôles viennent du registre de l'équipage, pas de l'ancien jeton :
  un rôle retiré entre-temps ne revient pas.

### Le défi Bearer

Sur un 401, RFC 6750 (section 3) demande un en-tête `WWW-Authenticate`. Micronaut Security 5.4 le fournit pour
Basic, pas pour Bearer : le premier test a reçu `null`. `DefiBearer` implémente
`WwwAuthenticateChallengeProvider` et renvoie `Bearer realm="station-aot1"`.

### Le manuel de bord

Le schéma `badge` devient `type: http, scheme: bearer, bearerFormat: JWT`. `/login` et `/oauth/access_token`
n'ont pas de contrôleur dans la station : le processeur OpenAPI ne les voit pas. Ils sont décrits à la main dans
`openapi/acces.yml`, que `micronaut.openapi.additional.files=openapi` fusionne dans la spécification générée.
Modifier seulement `openapi.properties` ne relance pas le processeur : il faut un `clean`.

## Les tests

| Test | Ce qu'il montre |
|---|---|
| `ControleAccesTest` (9) | jetons délivrés, mot de passe refusé, claims `sub`/`roles`/durée, Basic refusé, jeton falsifié refusé, rafraîchissement, révocation (le jeton d'accès reste valide), empreinte en base |
| `BadgeEquipageTest` (8) | les règles de l'ép. 11, avec jeton ; 401 avec `WWW-Authenticate: Bearer realm="station-aot1"` |
| `ManuelDeBordTest` (+1) | schéma Bearer JWT, `/login` et `/oauth/access_token` dans la spécification |

`Badges.vega(client, requete)` se connecte une fois sur `/login` et réutilise le jeton.

Contrôle par mutation : sans le test de révocation dans `ArchivisteDesJetons`,
`rendreSonBadgeRevoqueLesJetonsDeRafraichissement` échoue (`nothing was thrown`).

## Architecture du module

```
ep12-controle-acces/
├── openapi/acces.yml                       (/login et /oauth/access_token, fusionnés dans le manuel)
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── acces/                      (nouveau)
    │   │   │   ├── ArchivisteDesJetons     (RefreshTokenPersistence)
    │   │   │   ├── JetonRafraichissement, RegistreJetons
    │   │   │   ├── DeconnexionController   (/equipage/deconnexion)
    │   │   │   └── DefiBearer              (WWW-Authenticate: Bearer)
    │   │   └── badge/                      (ép. 11, inchangé)
    │   └── resources/
    │       ├── application.yml             (port 8212, bearer, secrets de démonstration)
    │       └── db/migration/V3__jetons_rafraichissement.sql
    └── test/java/fr/eletutour/station/acces/ControleAccesTest
```

## Et après ?

La table des jetons de rafraîchissement grandit d'une ligne à chaque connexion, et personne ne la vide. L'épisode 13
donne une horloge à la station : `@Scheduled` en `fixedDelay` et en `cron`, et `TaskScheduler` pour une tâche
programmée à la demande.
