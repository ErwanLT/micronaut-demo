package fr.eletutour.station.geode;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.exceptions.DataAccessException;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.http.annotation.Status;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;

import java.util.List;
import java.util.Optional;

/**
 * Le carnet sur HTTP. Le pilote MongoDB utilisé ici est synchrone : le contrôleur quitte la boucle d'événements.
 */
@Controller("/geode/echantillons")
@ExecuteOn(TaskExecutors.BLOCKING)
class EchantillonsController {

    private final CarnetDePrelevements carnet;

    EchantillonsController(CarnetDePrelevements carnet) {
        this.carnet = carnet;
    }

    @Post
    @Status(HttpStatus.CREATED)
    Echantillon deposer(@Body Echantillon echantillon) {
        try {
            return carnet.save(echantillon);
        } catch (DataAccessException refus) {
            // Micronaut Data enveloppe l'erreur du pilote : la cause dit si l'index unique a refusé l'écriture.
            if (refus.getCause() instanceof MongoWriteException ecriture
                    && ecriture.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                throw new HttpStatusException(HttpStatus.CONFLICT,
                        "l'échantillon " + echantillon.code() + " est déjà au carnet");
            }
            throw refus;
        }
    }

    /** Un {@code Optional} vide devient un 404. */
    @Get("/{id}")
    Optional<Echantillon> lire(String id) {
        return carnet.findById(id);
    }

    @Get
    List<Echantillon> chercher(@QueryValue @Nullable TypeEchantillon type, @QueryValue @Nullable String secteur) {
        if (type != null) {
            return carnet.findByTypeOrderByPreleveLeDesc(type);
        }
        if (secteur != null) {
            return carnet.findBySiteSecteur(secteur);
        }
        return carnet.findAll();
    }

    @Get("/seuil")
    List<Echantillon> auDessus(@QueryValue String grandeur, @QueryValue double min) {
        return carnet.auDessusDe(grandeur, min);
    }
}
