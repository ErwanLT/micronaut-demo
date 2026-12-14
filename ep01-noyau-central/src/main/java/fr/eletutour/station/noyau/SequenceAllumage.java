package fr.eletutour.station.noyau;

import fr.eletutour.station.noyau.energie.SourceEnergie;
import fr.eletutour.station.noyau.exploration.Sonde;
import fr.eletutour.station.noyau.survie.SupportVie;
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
import java.util.concurrent.CopyOnWriteArrayList;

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
    // Écrite par l'écouteur de démarrage, lue depuis d'autres threads : une liste sûre en concurrence.
    private final List<String> etapes = new CopyOnWriteArrayList<>();

    public SequenceAllumage(Clock horloge,
                            SourceEnergie sourcePrincipale,
                            @Named("secours") SourceEnergie sourceSecours,
                            SupportVie supportVie,
                            Provider<Sonde> lanceurSondes) {
        this.horloge = horloge;
        this.sourcePrincipale = sourcePrincipale;
        this.sourceSecours = sourceSecours;
        this.supportVie = supportVie;
        this.lanceurSondes = lanceurSondes;
    }

    @EventListener
    void onStartup(StartupEvent event) {
        etape("Horloge de bord synchronisée : " + Instant.now(horloge));
        etape("Énergie : " + sourcePrincipale.nom() + " (" + sourcePrincipale.puissanceKw() + " kW), secours : "
                + sourceSecours.nom() + " (" + sourceSecours.puissanceKw() + " kW)");
        etape("Support de vie : " + (supportVie.estActif() ? "actif" : "inactif"));
        // Provider : chaque get() fabrique une nouvelle sonde, puisque Sonde est @Prototype.
        Sonde premiere = lanceurSondes.get();
        Sonde seconde = lanceurSondes.get();
        etape("Sondes lancées : " + premiere.identifiant() + ", " + seconde.identifiant());
    }

    private void etape(String message) {
        etapes.add(message);
        LOG.info("[{}] {}", etapes.size(), message);
    }

    public List<String> etapes() {
        return List.copyOf(etapes);
    }
}
