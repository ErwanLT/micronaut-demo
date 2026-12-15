package fr.eletutour.station.tempestas;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Status;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.http.sse.Event;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;

/**
 * Les bulletins de tempête, en Server-Sent Events : une connexion HTTP qui reste ouverte, et le serveur qui écrit
 * dedans à chaque bulletin. Le navigateur sait s'y abonner ({@code EventSource}) et se reconnecte seul après une
 * coupure, en renvoyant l'identifiant du dernier événement reçu.
 */
@Controller("/tempete/bulletins")
class BulletinsController {

    private final VigieMeteo vigie;

    BulletinsController(VigieMeteo vigie) {
        this.vigie = vigie;
    }

    @Get(produces = MediaType.TEXT_EVENT_STREAM)
    Publisher<Event<Object>> ecouter(@Header("Last-Event-ID") @Nullable Long dernierRecu) {
        Event<Object> veille = Event.<Object>of(new Veille(vigie.dernierNumero())).name("veille");
        Flux<Event<Object>> bulletins = vigie.depuis(dernierRecu)
                .map(b -> Event.<Object>of(b).name("bulletin").id(String.valueOf(b.numero())));
        return Flux.concat(Flux.just(veille), bulletins);
    }

    @Post
    @Status(HttpStatus.CREATED)
    Bulletin emettre(@Body ReleveVent releve) {
        if (releve.ventKmh() < 0) {
            throw new HttpStatusException(HttpStatus.BAD_REQUEST, "un vent ne souffle pas à " + releve.ventKmh() + " km/h");
        }
        return vigie.emettre(releve.ventKmh());
    }
}
