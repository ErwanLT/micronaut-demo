package fr.eletutour.station.ferrum;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Consumes;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Produces;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.swagger.v3.oas.annotations.Hidden;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Le terminal du poste d'extraction : des pages HTML, pas du JSON.
 * <p>
 * Le contrôleur rend un {@link TableauDeLaMine} ; Micronaut Views (module JStachio) choisit l'écrivain qui le
 * transforme en HTML grâce à {@code text/html}. Un formulaire accepté est suivi d'une redirection 303 vers la
 * page : un rafraîchissement du navigateur ne renvoie pas le formulaire une seconde fois.
 */
@Hidden
@Controller("/mine")
@Produces(MediaType.TEXT_HTML)
@ExecuteOn(TaskExecutors.BLOCKING)
class TerminalDeLaMine {

    private final FilonRepository filons;

    TerminalDeLaMine(FilonRepository filons) {
        this.filons = filons;
    }

    @Get
    TableauDeLaMine mine() {
        return tableau(null, "", List.of());
    }

    @Post("/extractions")
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> extraire(@Nullable String filon, @Nullable String tonnes) {
        List<String> erreurs = new ArrayList<>();
        Optional<Filon> cible = Optional.ofNullable(entier(filon)).flatMap(id -> filons.findById(id.longValue()));
        Integer quantite = entier(tonnes);

        if (cible.isEmpty()) {
            erreurs.add("aucun filon " + valeur(filon) + " à Ferrum");
        }
        if (quantite == null) {
            erreurs.add("« " + valeur(tonnes) + " » n'est pas un tonnage");
        } else if (quantite <= 0) {
            erreurs.add("le tonnage doit être positif");
        }
        if (erreurs.isEmpty() && filons.extraire(cible.get().id(), quantite) == 0) {
            Filon relu = filons.findById(cible.get().id()).orElseThrow();
            erreurs.add("le filon " + relu.nom() + " n'a plus que " + relu.resteTonnes() + " t");
        }
        if (!erreurs.isEmpty()) {
            return HttpResponse.status(HttpStatus.UNPROCESSABLE_ENTITY).body(tableau(filon, valeur(tonnes), erreurs));
        }
        return HttpResponse.seeOther(URI.create("/mine"));
    }

    private TableauDeLaMine tableau(@Nullable String choix, String tonnes, List<String> erreurs) {
        List<TableauDeLaMine.LigneFilon> lignes = filons.findAllOrderById().stream()
                .map(f -> TableauDeLaMine.LigneFilon.de(f, choix))
                .toList();
        return new TableauDeLaMine(lignes, tonnes, erreurs);
    }

    private static @Nullable Integer entier(@Nullable String saisie) {
        try {
            return saisie == null ? null : Integer.valueOf(saisie.strip());
        } catch (NumberFormatException illisible) {
            return null;
        }
    }

    private static String valeur(@Nullable String saisie) {
        return saisie == null ? "" : saisie;
    }
}
