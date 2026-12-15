package fr.eletutour.station.sas.service;

import fr.eletutour.station.archives.ArchivisteDeBord;
import fr.eletutour.station.archives.CategorieJournal;
import fr.eletutour.station.sas.dto.Amarrage;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micronaut.context.annotation.Property;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.TaskScheduler;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;
import java.util.stream.IntStream;

/**
 * Le registre des quais : qui est amarré, et où. Les quais restent en mémoire ; chaque arrivée et chaque départ
 * est consigné dans les archives (ép. 9).
 */
@Singleton
public class RegistreAmarrage {

    private final Clock horloge;
    private final int nombreQuais;
    private final ArchivisteDeBord archiviste;
    private final List<Amarrage> amarrages = new ArrayList<>();
    private final TaskScheduler planificateur;
    private final Duration dureeEscale;
    /** Les rappels de fin d'escale en attente, un par vaisseau à quai. */
    private final Map<String, ScheduledFuture<?>> rappels = new HashMap<>();
    private final Counter acceptes;
    private final Counter refuses;

    public RegistreAmarrage(Clock horloge, @Property(name = "station.sas.quais") int nombreQuais,
                            ArchivisteDeBord archiviste,
                            @Named(TaskExecutors.SCHEDULED) TaskScheduler planificateur,
                            @Property(name = "station.sas.duree-escale") Duration dureeEscale,
                            MeterRegistry metriques) {
        this.horloge = horloge;
        this.nombreQuais = nombreQuais;
        this.archiviste = archiviste;
        this.planificateur = planificateur;
        this.dureeEscale = dureeEscale;
        // Ép. 14 : les balises du sas. Les jauges lisent l'état au moment de la collecte, rien à mettre à jour.
        this.acceptes = Counter.builder("station.amarrages").tag("resultat", "accepte")
                .description("Demandes d'amarrage, par résultat").register(metriques);
        this.refuses = Counter.builder("station.amarrages").tag("resultat", "refuse")
                .description("Demandes d'amarrage, par résultat").register(metriques);
        Gauge.builder("station.quais.occupes", this, r -> r.amarrages().size())
                .description("Quais occupés").register(metriques);
        Gauge.builder("station.quais.capacite", () -> nombreQuais).description("Quais de la station").register(metriques);
    }

    /** Attribue le premier quai libre. Synchronisé : deux vaisseaux ne doivent pas recevoir le même quai. */
    public synchronized Amarrage amarrer(DemandeAmarrage demande) {
        try {
            Amarrage amarrage = attribuerQuai(demande);
            acceptes.increment();
            return amarrage;
        } catch (AmarrageRefuseException refus) {
            refuses.increment();
            throw refus;
        }
    }

    private Amarrage attribuerQuai(DemandeAmarrage demande) {
        if (trouver(demande.immatriculation()).isPresent()) {
            throw new AmarrageRefuseException(demande.immatriculation(),
                    "le vaisseau " + demande.immatriculation() + " est déjà amarré");
        }
        int quai = IntStream.rangeClosed(1, nombreQuais)
                .filter(numero -> amarrages.stream().noneMatch(a -> a.quai() == numero))
                .findFirst()
                .orElseThrow(() -> new AmarrageRefuseException(demande.immatriculation(),
                        "aucun quai libre sur les " + nombreQuais + " de la station"));
        Amarrage amarrage = new Amarrage(quai, demande.immatriculation(), demande.nomVaisseau(),
                demande.equipage(), Instant.now(horloge));
        amarrages.add(amarrage);
        archiviste.consigner(CategorieJournal.AMARRAGE,
                amarrage.immatriculation() + " (" + amarrage.nomVaisseau() + ") amarré au quai " + quai);
        // Une tâche ponctuelle, programmée à la demande : pas d'annotation possible, la durée part de cet amarrage.
        rappels.put(amarrage.immatriculation(), planificateur.schedule(dureeEscale, () -> finDEscale(amarrage)));
        return amarrage;
    }

    /** Libère le quai du vaisseau. Renvoie false si le vaisseau n'était pas amarré. */
    public synchronized boolean liberer(String immatriculation) {
        Optional<Amarrage> amarrage = trouver(immatriculation);
        amarrage.ifPresent(a -> {
            amarrages.remove(a);
            ScheduledFuture<?> rappel = rappels.remove(immatriculation);
            if (rappel != null) {
                rappel.cancel(false);
            }
            archiviste.consigner(CategorieJournal.AMARRAGE, immatriculation + " a quitté le quai " + a.quai());
        });
        return amarrage.isPresent();
    }

    public synchronized List<Amarrage> amarrages() {
        return amarrages.stream().sorted(Comparator.comparingInt(Amarrage::quai)).toList();
    }

    private synchronized void finDEscale(Amarrage amarrage) {
        rappels.remove(amarrage.immatriculation());
        archiviste.consigner(CategorieJournal.AMARRAGE, "fin d'escale de " + amarrage.immatriculation()
                + " au quai " + amarrage.quai() + " : départ attendu");
    }

    private Optional<Amarrage> trouver(String immatriculation) {
        return amarrages.stream().filter(a -> a.immatriculation().equals(immatriculation)).findFirst();
    }
}
