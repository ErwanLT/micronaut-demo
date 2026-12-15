package fr.eletutour.station.noyau.derivation;

import jakarta.inject.Singleton;

/**
 * Un banc de diagnostic, présent seulement dans les tests : il fait passer dans la dérivation
 * les cas que les vrais circuits de la station ne produisent pas (panne, méthode sans retour, appel interne).
 */
@Singleton
public class DiagnosticCircuit {

    @Derivation
    public String ping() {
        return "pong";
    }

    @Derivation
    public void reinitialiser() {
    }

    @Derivation
    public void exploser() {
        throw new IllegalStateException("court-circuit");
    }

    @Derivation
    public void surchauffer() {
        throw new AssertionError("surchauffe");
    }

    /** Pas annotée : elle appelle {@link #ping()} sur la même instance. */
    public String pingInterne() {
        return ping();
    }
}
