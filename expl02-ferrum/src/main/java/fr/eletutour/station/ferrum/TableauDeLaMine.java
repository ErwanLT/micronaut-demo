package fr.eletutour.station.ferrum;

import io.jstach.jstache.JStache;

import java.util.List;

/**
 * Le modèle de la page du terminal. {@link JStache} relie ce record au template : le processeur d'annotations
 * de JStachio vérifie à la compilation que chaque {@code {{variable}}} du template existe ici, et génère la
 * classe Java qui écrit le HTML.
 *
 * @param filons  les lignes du tableau
 * @param tonnes  la saisie à remettre dans le formulaire après un refus
 * @param erreurs les raisons du refus, vides quand tout va bien
 */
@JStache(path = "views/mine.mustache")
public record TableauDeLaMine(List<LigneFilon> filons, String tonnes, List<String> erreurs) {

    /** Une ligne du tableau, et l'option correspondante dans la liste des filons. */
    public record LigneFilon(long id, String nom, String minerai, int reserve, int extrait, int reste,
                             int pourcentage, boolean choisi) {

        static LigneFilon de(Filon filon, String choix) {
            int pourcentage = (int) Math.round(100.0 * filon.extraitTonnes() / filon.reserveTonnes());
            return new LigneFilon(filon.id(), filon.nom(), filon.minerai(), filon.reserveTonnes(),
                    filon.extraitTonnes(), filon.resteTonnes(), pourcentage, String.valueOf(filon.id()).equals(choix));
        }
    }
}
