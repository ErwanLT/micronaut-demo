# Épisode 5 : la Quarantaine 🧪

![Couverture — Épisode 5 : la Quarantaine](cover.jpg)

> *« Le sas est ouvert. Encore faut-il contrôler ce qui entre : un vaisseau mal immatriculé ou mal désinfecté
> reste dehors, et on lui dit pourquoi. »*

Cinquième module de la Station AOT-1. On repart du sas d'amarrage (ép. 4) et on y installe un poste de quarantaine :
les vaisseaux demandent un quai par `POST`, la demande est **validée** avant d'atteindre le service, et chaque refus
revient au format **`application/problem+json`** (RFC 9457).

## Concept : la quarantaine

| Élément de la station | Équivalent technique |
|---|---|
| Le formulaire d'amarrage | Le record `DemandeAmarrage`, annoté de contraintes Jakarta |
| Le contrôle sanitaire | `@Valid` sur le `@Body`, `@Pattern` sur un paramètre de chemin |
| Le test de désinfection | La contrainte maison `@DesinfectionRecente` et son validateur (un bean) |
| Le registre des quais | `RegistreAmarrage`, en mémoire, 2 quais configurables |
| Le bulletin de refus | `application/problem+json` : `micronaut-problem-json` et un `ExceptionHandler` |
| Le canal radio (port) | `micronaut.server.port: 8205` |

## Lancer la station

Depuis la racine du projet :

```bash
./mvnw -pl ep05-quarantaine mn:run
```

Ou par le jar :

```bash
./mvnw -pl ep05-quarantaine -am package -DskipTests
java -jar ep05-quarantaine/target/ep05-quarantaine-1.0-SNAPSHOT.jar
```

Les tests :

```bash
./mvnw -pl ep05-quarantaine -am test
```

### Demander un quai

```bash
curl -i -H 'Content-Type: application/json' \
     -d '{"immatriculation":"VEG-1042","nomVaisseau":"Cargo Vega","equipage":4,"derniereDesinfection":"2026-12-12"}' \
     http://localhost:8205/sas/amarrages
```

```
HTTP/1.1 201 Created
content-type: application/json

{"quai":1,"immatriculation":"VEG-1042","nomVaisseau":"Cargo Vega","equipage":4,"arrivee":"2026-12-15T06:11:41.894304Z"}
```

`derniereDesinfection` doit dater de 30 jours au plus : adaptez la date au jour où vous lancez la commande.

### Une demande refusée par la quarantaine

```bash
curl -i -H 'Content-Type: application/json' \
     -d '{"immatriculation":"vega","nomVaisseau":"","equipage":0,"derniereDesinfection":"2026-10-31"}' \
     http://localhost:8205/sas/amarrages
```

```
HTTP/1.1 400 Bad Request
Content-Type: application/problem+json

{"type":"https://zalando.github.io/problem/constraint-violation","title":"Constraint Violation","status":400,
 "violations":[{"field":"amarrer.demande.equipage","message":"must be greater than or equal to 1"},
               {"field":"amarrer.demande.nomVaisseau","message":"must not be blank"},
               {"field":"amarrer.demande.immatriculation","message":"doit suivre le format AAA-0000"},
               {"field":"amarrer.demande.derniereDesinfection","message":"désinfection de plus de 30 jours : quarantaine obligatoire"}]}
```

(Réponse réelle, coupée sur plusieurs lignes pour la lecture.) Les quatre violations arrivent ensemble : le vaisseau
sait tout ce qu'il doit corriger en une fois.

### Un refus métier

La demande est valide, mais la station ne peut pas l'accueillir : vaisseau déjà à quai, ou plus de quai libre.

```
HTTP/1.1 409 Conflict
Content-Type: application/problem+json

{"type":"https://station-aot1.example/problemes/amarrage-refuse","title":"Amarrage refusé","status":409,"detail":"aucun quai libre sur les 2 de la station","instance":"/sas/amarrages","immatriculation":"LYR-3310"}
```

Les autres routes :

```bash
curl http://localhost:8205/sas/amarrages                    # les vaisseaux à quai
curl -i -X DELETE http://localhost:8205/sas/amarrages/VEG-1042  # départ : 204
curl -i -X DELETE http://localhost:8205/sas/amarrages/ZZZ-0000  # vaisseau absent : 404
```

```
HTTP/1.1 404 Not Found
content-type: application/problem+json

{"type":"https://station-aot1.example/problemes/vaisseau-absent","title":"Vaisseau absent","status":404,"detail":"aucun vaisseau ZZZ-0000 à quai","instance":"/sas/amarrages/ZZZ-0000","immatriculation":"ZZZ-0000"}
```

## Les concepts, un par un

### Les contraintes Jakarta sur le DTO

```java
@Serdeable
public record DemandeAmarrage(
        @NotBlank
        @Pattern(regexp = "[A-Z]{3}-\\d{4}", message = "doit suivre le format AAA-0000")
        String immatriculation,

        @NotBlank
        @Size(max = 40)
        String nomVaisseau,

        @Min(1)
        @Max(12)
        int equipage,

        @NotNull
        @DesinfectionRecente
        LocalDate derniereDesinfection) {
}
```

Le contrôleur demande la validation avec `@Valid` :

```java
@Post
@Status(HttpStatus.CREATED)
public Amarrage amarrer(@Body @Valid DemandeAmarrage demande) {
    return registre.amarrer(demande);
}
```

Une contrainte peut aussi se poser directement sur un paramètre, ici le chemin de `DELETE /sas/amarrages/{immatriculation}` :

```java
@Delete("/{immatriculation}")
public HttpResponse<Void> depart(@Pattern(regexp = "[A-Z]{3}-\\d{4}", message = "doit suivre le format AAA-0000")
                                 String immatriculation) { ... }
```

Le module déclare `micronaut-validation` et ajoute `micronaut-validation-processor` aux processeurs d'annotations.

### La contrainte maison : `@DesinfectionRecente`

```java
@Constraint(validatedBy = {})
public @interface DesinfectionRecente {
    String message() default "désinfection trop ancienne : quarantaine obligatoire";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

`validatedBy` reste vide. Chez Micronaut, le validateur est un **bean** qui implémente
`io.micronaut.validation.validator.constraints.ConstraintValidator`, trouvé par le conteneur. Il peut donc recevoir
des dépendances, ici l'horloge de bord (ép. 1) et la durée de validité configurée (ép. 2) :

```java
@Singleton
public class DesinfectionRecenteValidator implements ConstraintValidator<DesinfectionRecente, LocalDate> {

    public DesinfectionRecenteValidator(Clock horloge,
                                        @Property(name = "station.quarantaine.validite-jours") int validiteJours) { ... }

    @Override
    public boolean isValid(@Nullable LocalDate derniereDesinfection,
                           AnnotationValue<DesinfectionRecente> annotation,
                           ConstraintValidatorContext context) {
        if (derniereDesinfection == null) {
            return true; // @NotNull s'en charge
        }
        context.messageTemplate("désinfection de plus de " + validiteJours + " jours : quarantaine obligatoire");
        return !derniereDesinfection.isBefore(LocalDate.now(horloge).minusDays(validiteJours));
    }
}
```

La signature n'est pas celle de Jakarta : le validateur reçoit l'annotation sous forme d'`AnnotationValue`, lue dans
les métadonnées générées, et non par réflexion.

### Les erreurs au format `problem+json`

Avec `micronaut-problem-json` sur le classpath, les erreurs du framework changent de format sans une ligne de code :
violations de contraintes, JSON illisible, route inconnue, méthode non autorisée. Toutes sortent en
`application/problem+json`. Par défaut, le module ne recopie pas les messages des exceptions dans la réponse. Une
`HttpStatusException(NOT_FOUND, "aucun vaisseau ZZZ-0000 à quai")` levée par un contrôleur sort ainsi :
`{"type":"about:blank","status":404}`. Le message est perdu, et le client ne sait pas ce qui manque.

Les refus du sas ne passent donc pas par `HttpStatusException`. Le service et le contrôleur lèvent des exceptions qui
ne connaissent pas HTTP, toutes filles de `RefusSas`. Chacune déclare son type de problème, son titre et son statut :

```java
public abstract sealed class RefusSas extends RuntimeException permits AmarrageRefuseException, VaisseauAbsentException {
    // immatriculation(), type(), titre(), statut()
}

throw new AmarrageRefuseException(demande.immatriculation(), "aucun quai libre sur les " + nombreQuais + " de la station");
throw new VaisseauAbsentException(immatriculation);
```

Un seul handler les traduit toutes. Micronaut choisit le handler d'après la hiérarchie de l'exception : un
`ExceptionHandler<RefusSas, ...>` reçoit chaque sous-classe.

```java
@Singleton
@Produces(MediaType.APPLICATION_JSON_PROBLEM)
public class RefusSasHandler implements ExceptionHandler<RefusSas, HttpResponse<ProblemeAmarrage>> {

    @Override
    public HttpResponse<ProblemeAmarrage> handle(HttpRequest request, RefusSas refus) {
        ProblemeAmarrage probleme = new ProblemeAmarrage(refus.type(), refus.titre(), refus.statut().getCode(),
                refus.getMessage(), URI.create(request.getPath()), refus.immatriculation());
        return HttpResponse.<ProblemeAmarrage>status(refus.statut())
                .contentType(MediaType.APPLICATION_JSON_PROBLEM_TYPE)
                .body(probleme);
    }
}
```

Le type de média vient de `io.micronaut.http.MediaType`. La constante équivalente de micronaut-problem-json,
`ProblemErrorResponseProcessor.APPLICATION_PROBLEM_JSON`, est dépréciée et marquée pour suppression : la classe est
remplacée par `ProblemJsonErrorResponseBodyProvider`.

`ProblemeAmarrage` est un record `@Serdeable` avec les champs de la RFC 9457 (`type`, `title`, `status`, `detail`,
`instance`) et un membre d'extension, `immatriculation`, placé au même niveau comme le demande la RFC.

Pourquoi pas le `Problem` de Zalando, que `micronaut-problem-json` utilise pour ses propres erreurs ? Deux essais l'ont
écarté :

- renvoyé tel quel en corps de réponse, un `ThrowableProblem` est une exception : il est sérialisé avec son
  `stackTrace` complet, une pile d'appels Java exposée au client ;
- passé à l'`ErrorResponseProcessor` du module, il perd sa pile d'appels, mais l'extension sort imbriquée dans un
  objet `"parameters": {"immatriculation": ...}`, et non au premier niveau.

Les tests du conflit et du vaisseau absent comparent donc le JSON entier, relu en `Map`, et non des fragments de
texte : c'est ainsi qu'ont été révélés ces deux écarts, puis le 404 muet.

### Le registre des quais

`RegistreAmarrage` attribue le premier quai libre parmi `station.sas.quais` (2 par défaut). Ses méthodes sont
`synchronized` : deux requêtes simultanées ne doivent pas recevoir le même quai. Il reste en mémoire ; les
Archives Cryogéniques (ép. 9) lui donneront une base de données.

## Sous le capot

La validation n'utilise pas la réflexion, mais elle n'est pas non plus « compilée » en code de vérification
spécifique. Le processeur d'annotations **recopie les contraintes dans les métadonnées générées**, et le validateur
de Micronaut les lit à l'exécution.

```bash
javap -c -constants -p -cp ep05-quarantaine/target/classes 'fr.eletutour.station.sas.dto.$DemandeAmarrage$Introspection' \
  | grep -oE 'String (jakarta\.validation\.constraints\.[A-Za-z]+|\[A-Z[^ ]*)' | sort -u
```

```
String [A-Z]{3}-\\d{4}
String jakarta.validation.constraints.Max
String jakarta.validation.constraints.Min
String jakarta.validation.constraints.NotBlank
String jakarta.validation.constraints.NotNull
String jakarta.validation.constraints.Pattern
String jakarta.validation.constraints.Size
```

L'expression régulière elle-même est une constante de `$DemandeAmarrage$Introspection`.

La validation des paramètres de méthode passe par l'AOP de l'épisode 3. Les contraintes posées sur les paramètres
du contrôleur (`@Valid` sur le corps, `@Pattern` sur le chemin) font générer `$AmarrageController$Definition$Intercepted` :
un intercepteur de validation entoure l'appel, exactement comme la dérivation entourait `ReacteurFusion.nom()`.
`StationController`, qui n'a aucune contrainte, n'a pas de sous-classe interceptée. C'est aussi pourquoi le chemin des
violations commence par le nom de la méthode : `amarrer.demande.immatriculation`.

`DefinitionsGenereesTest` vérifie ces deux points : la regex présente dans l'introspection, et le contrôleur
intercepté.

## Architecture du module

```
ep05-quarantaine/
└── src
    ├── main
    │   ├── java/fr/eletutour/station
    │   │   ├── Application.java
    │   │   ├── noyau/                  (hérité des ép. 1-4, inchangé)
    │   │   └── sas/
    │   │       ├── controller/         StationController, AmarrageController (nouveau)
    │   │       ├── service/            StationService, RegistreAmarrage, RefusSas et ses deux refus
    │   │       ├── dto/                EtatStation, DemandeAmarrage, Amarrage
    │   │       ├── quarantaine/        @DesinfectionRecente et son validateur
    │   │       └── erreur/             RefusSasHandler, ProblemeAmarrage
    │   └── resources/
    │       ├── application.yml         (port 8205, station.sas.quais, station.quarantaine.validite-jours)
    │       ├── application-mission.yml
    │       └── logback.xml
    └── test
        ├── java/fr/eletutour/station
        │   ├── noyau/                  (tests ép. 1-4, + contraintes et interception)
        │   └── sas/controller/         StationControllerTest, AmarrageControllerTest
        └── resources/
            └── application-test.yml    (port aléatoire pour les tests)
```

## Et après ?

L'épisode 6 rédige le manuel de bord : une documentation OpenAPI générée à la compilation, avec ces réponses
d'erreur documentées.
