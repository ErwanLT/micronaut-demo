package fr.eletutour.station.voisinage;

import jakarta.inject.Singleton;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Les pannes du simulateur : après {@link #declencher(int)}, chaque sonde échoue à ses n prochains appels.
 * Compte aussi les appels reçus, pour voir les boucliers travailler.
 */
@Singleton
public class PluieDeMeteorites {

    private final Map<String, AtomicInteger> appels = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> pannesRestantes = new ConcurrentHashMap<>();
    private volatile int pannesParSonde;

    public void declencher(int pannes) {
        pannesParSonde = pannes;
        pannesRestantes.clear();
    }

    public void calmer() {
        declencher(0);
        appels.clear();
    }

    /** Enregistre un appel et dit si la sonde est touchée cette fois-ci. */
    public boolean touche(String indicatif) {
        appels.computeIfAbsent(indicatif, i -> new AtomicInteger()).incrementAndGet();
        AtomicInteger restantes = pannesRestantes.computeIfAbsent(indicatif, i -> new AtomicInteger(pannesParSonde));
        return restantes.getAndUpdate(n -> Math.max(0, n - 1)) > 0;
    }

    public int appels(String indicatif) {
        AtomicInteger compteur = appels.get(indicatif);
        return compteur == null ? 0 : compteur.get();
    }
}
