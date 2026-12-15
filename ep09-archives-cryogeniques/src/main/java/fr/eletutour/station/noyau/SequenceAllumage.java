package fr.eletutour.station.noyau;

import fr.eletutour.station.noyau.derivation.Derivation;
import fr.eletutour.station.noyau.energie.SourceEnergie;
import fr.eletutour.station.noyau.exploration.Sonde;
import fr.eletutour.station.noyau.survie.SupportVie;
import fr.eletutour.station.noyau.tableaudebord.BadgeDeMission;
import fr.eletutour.station.noyau.tableaudebord.StationProperties;
import io.micronaut.context.annotation.Value;
import io.micronaut.context.event.StartupEvent;
import io.micronaut.runtime.event.annotation.EventListener;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * La séquence d'allumage de la station, déclenchée au démarrage du contexte.
 * <p>
 * Tout arrive par le constructeur : Micronaut connaît l'ordre de construction dès la compilation.
 */
@Singleton
public class SequenceAllumage {

    private static final Logger LOG = LoggerFactory.getLogger(SequenceAllumage.class);

    private final Clock horloge;
    private final SourceEnergie sourcePrincipale;
    private final SourceEnergie sourceSecours;
    private final SupportVie supportVie;
    private final Provider<Sonde> lanceurSondes;
    private final StationProperties station;
    private final Optional<BadgeDeMission> badgeDeMission;
    private final String canalCommunication;
    // Écrite par l'écouteur de démarrage, lue depuis d'autres threads : une liste sûre en concurrence.
    private final List<String> etapes = new CopyOnWriteArrayList<>();
    private final List<String> sondesLancees = new CopyOnWriteArrayList<>();

    public SequenceAllumage(Clock horloge,
                            SourceEnergie sourcePrincipale,
                            @Named("secours") SourceEnergie sourceSecours,
                            SupportVie supportVie,
                            Provider<Sonde> lanceurSondes,
                            StationProperties station,
                            Optional<BadgeDeMission> badgeDeMission,
                            @Value("${station.canal-communication:UHF-1}") String canalCommunication) {
        this.horloge = horloge;
        this.sourcePrincipale = sourcePrincipale;
        this.sourceSecours = sourceSecours;
        this.supportVie = supportVie;
        this.lanceurSondes = lanceurSondes;
        this.station = station;
        this.badgeDeMission = badgeDeMission;
        this.canalCommunication = canalCommunication;
    }

    @EventListener
    @Derivation
    void onStartup(StartupEvent event) {
        etape("Station " + station.nom() + " — secteur " + station.secteur()
                + " — alerte " + station.niveauAlerte() + " — canal " + canalCommunication);
        badgeDeMission.ifPresent(badge -> etape("Mission : " + badge.nom()));
        etape("Horloge de bord synchronisée : " + Instant.now(horloge));
        etape("Énergie : " + sourcePrincipale.nom() + " (" + sourcePrincipale.puissanceKw() + " kW), secours : "
                + sourceSecours.nom() + " (" + sourceSecours.puissanceKw() + " kW)");
        etape("Support de vie : " + (supportVie.estActif() ? "actif" : "inactif"));
        // Provider : chaque get() fabrique une nouvelle sonde, puisque Sonde est @Prototype.
        String sondes = IntStream.range(0, station.sondesAuDecollage())
                .mapToObj(i -> {
                    String id = lanceurSondes.get().identifiant().toString();
                    sondesLancees.add(id);
                    return id;
                })
                .collect(Collectors.joining(", "));
        etape("Sondes lancées : " + sondes);
    }

    private void etape(String message) {
        etapes.add(message);
        LOG.info("[{}] {}", etapes.size(), message);
    }

    public List<String> etapes() {
        return List.copyOf(etapes);
    }

    public List<String> sondesLancees() {
        return List.copyOf(sondesLancees);
    }

    public StationProperties station() {
        return station;
    }

    public String canalCommunication() {
        return canalCommunication;
    }
}
