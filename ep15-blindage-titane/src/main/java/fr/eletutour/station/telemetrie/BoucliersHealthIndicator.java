package fr.eletutour.station.telemetrie;

import fr.eletutour.station.communication.BaieCommunication;
import io.micronaut.health.HealthStatus;
import io.micronaut.management.health.indicator.AbstractHealthIndicator;
import io.micronaut.management.health.indicator.annotation.Readiness;
import io.micronaut.retry.CircuitState;
import jakarta.inject.Singleton;

import java.util.Map;

/**
 * L'état des boucliers déflecteurs (ép. 8) dans la santé de la station.
 * <p>
 * Disjoncteur ouvert : les sondes voisines ne répondent plus, mais la station sert encore ses derniers relevés
 * connus. Elle est dégradée, pas hors service : le statut {@code DEGRADE} reste « opérationnel », et
 * {@code /health} répond toujours 200. Un statut {@code DOWN} ferait retirer la station du trafic pour une panne
 * qui n'est pas la sienne.
 */
@Singleton
@Readiness
public class BoucliersHealthIndicator extends AbstractHealthIndicator<Map<String, String>> {

    static final HealthStatus DEGRADE = new HealthStatus("DEGRADE", "sondes voisines injoignables", true, 1);

    private final BaieCommunication baie;

    public BoucliersHealthIndicator(BaieCommunication baie) {
        this.baie = baie;
    }

    @Override
    protected Map<String, String> getHealthInformation() {
        CircuitState etat = baie.etatBouclier();
        healthStatus = etat == CircuitState.OPEN ? DEGRADE : HealthStatus.UP;
        return Map.of("disjoncteur", etat.name());
    }

    @Override
    protected String getName() {
        return "boucliers";
    }
}
