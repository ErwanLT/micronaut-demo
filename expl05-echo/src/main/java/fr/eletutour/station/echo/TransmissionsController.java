package fr.eletutour.station.echo;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import jakarta.validation.Valid;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * La station confie une transmission au relais et reprend aussitôt son travail : 202 Accepted, avec l'identifiant
 * qui permettra de la retrouver une fois archivée par Écho.
 */
@Controller("/echo/transmissions")
@ExecuteOn(TaskExecutors.BLOCKING)
class TransmissionsController {

    private final EmetteurStation emetteur;
    private final TransmissionsRecues recues;
    private final Clock horloge;

    TransmissionsController(EmetteurStation emetteur, TransmissionsRecues recues, Clock horloge) {
        this.emetteur = emetteur;
        this.recues = recues;
        this.horloge = horloge;
    }

    @Post
    HttpResponse<Map<String, String>> transmettre(@Body @Valid DemandeTransmission demande) {
        Transmission transmission = new Transmission(UUID.randomUUID(), demande.emetteur(), demande.contenu(),
                Instant.now(horloge));
        emetteur.transmettre(transmission.emetteur(), transmission);
        return HttpResponse.accepted().body(Map.of("id", transmission.id().toString()));
    }

    /** Un {@code Optional} vide devient un 404 : pas encore archivée, ou jamais. */
    @Get("/{id}")
    Optional<TransmissionRecue> lire(UUID id) {
        return recues.findById(id);
    }
}
