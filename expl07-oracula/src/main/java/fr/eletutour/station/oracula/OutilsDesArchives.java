package fr.eletutour.station.oracula;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import fr.eletutour.station.archives.CategorieJournal;
import fr.eletutour.station.archives.EntreeJournal;
import fr.eletutour.station.archives.JournalDeBordRepository;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;

/**
 * Les outils que le modèle peut demander. C'est l'application qui les exécute, sur les archives de l'ép. 9 : le
 * modèle n'a jamais accès à la base, il reçoit seulement ce que ces méthodes rendent.
 * <p>
 * Une demande hors des règles lève une {@link DemandeOutilRefuseeException} : son message est rendu au modèle
 * comme résultat de l'outil, pour qu'il se corrige ou l'explique.
 */
@Singleton
public class OutilsDesArchives {

    private static final Logger LOG = LoggerFactory.getLogger(OutilsDesArchives.class);

    static final int MAXIMUM = 20;

    private final JournalDeBordRepository journal;

    OutilsDesArchives(JournalDeBordRepository journal) {
        this.journal = journal;
    }

    @Tool("Les dernières entrées du journal de bord, des plus récentes aux plus anciennes.")
    public List<String> dernieresEntrees(@P("Combien d'entrées, entre 1 et 20.") int nombre) {
        LOG.info("Outil demandé : dernieresEntrees({})", nombre);
        if (nombre < 1 || nombre > MAXIMUM) {
            throw new DemandeOutilRefuseeException("entre 1 et " + MAXIMUM + " entrées, pas " + nombre);
        }
        return journal.findTop20OrderByHorodatageDesc().stream().limit(nombre).map(OutilsDesArchives::ligne).toList();
    }

    @Tool("Les entrées du journal de bord d'une catégorie : ALLUMAGE, AMARRAGE ou EQUIPAGE.")
    public List<String> entreesDeLaCategorie(@P("La catégorie, en majuscules.") String categorie) {
        LOG.info("Outil demandé : entreesDeLaCategorie({})", categorie);
        CategorieJournal lue = Arrays.stream(CategorieJournal.values())
                .filter(c -> c.name().equals(categorie)).findFirst()
                .orElseThrow(() -> new DemandeOutilRefuseeException(
                        "catégorie inconnue « " + categorie + " » : ALLUMAGE, AMARRAGE ou EQUIPAGE"));
        return journal.findByCategorieOrderByHorodatageDesc(lue).stream().map(OutilsDesArchives::ligne).toList();
    }

    private static String ligne(EntreeJournal entree) {
        return entree.horodatage() + " [" + entree.categorie() + "] " + entree.message();
    }
}
