package fr.eletutour.station.communication;

import io.micronaut.retry.CircuitState;
import io.micronaut.retry.event.CircuitClosedEvent;
import io.micronaut.retry.event.CircuitOpenEvent;
import io.micronaut.runtime.event.annotation.EventListener;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Le voyant du disjoncteur. Micronaut publie un événement quand il s'ouvre et quand il se referme ;
 * le tableau les écoute, comme la séquence d'allumage écoute le démarrage (ép. 1).
 */
@Singleton
public class TableauBouclier {

    private static final Logger LOG = LoggerFactory.getLogger(TableauBouclier.class);

    private volatile CircuitState etat = CircuitState.CLOSED;

    @EventListener
    void ouvert(CircuitOpenEvent event) {
        etat = CircuitState.OPEN;
        LOG.warn("Boucliers levés : disjoncteur ouvert sur {} ({})",
                event.getSource().getMethodName(), event.getThrowable().getMessage());
    }

    @EventListener
    void ferme(CircuitClosedEvent event) {
        etat = CircuitState.CLOSED;
        LOG.info("Boucliers baissés : disjoncteur refermé sur {}", event.getSource().getMethodName());
    }

    public CircuitState etat() {
        return etat;
    }
}
