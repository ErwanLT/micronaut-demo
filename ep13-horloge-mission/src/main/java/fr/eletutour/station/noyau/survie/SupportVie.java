package fr.eletutour.station.noyau.survie;

import fr.eletutour.station.noyau.energie.SourceEnergie;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Le système de support de vie : une seule instance pour toute la station.
 * <p>
 * La source d'énergie arrive par le constructeur. Aucune qualification : c'est donc la source {@code @Primary}.
 */
@Singleton
public class SupportVie {

    private static final Logger LOG = LoggerFactory.getLogger(SupportVie.class);

    private final SourceEnergie source;
    private boolean actif;

    public SupportVie(SourceEnergie source) {
        this.source = source;
    }

    /** Appelée par Micronaut une fois le bean construit et ses dépendances injectées. */
    @PostConstruct
    void miseSousTension() {
        actif = true;
        LOG.info("Support de vie sous tension, alimenté par : {}", source.nom());
    }

    /** Appelée par Micronaut à la fermeture du contexte. */
    @PreDestroy
    void miseEnVeille() {
        actif = false;
        LOG.info("Support de vie en veille");
    }

    public boolean estActif() {
        return actif;
    }

    public SourceEnergie source() {
        return source;
    }
}
