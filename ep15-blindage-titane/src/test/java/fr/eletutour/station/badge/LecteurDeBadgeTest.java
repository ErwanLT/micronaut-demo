package fr.eletutour.station.badge;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ép. 15 : en image native, PBKDF2 est environ 8 fois plus lent qu'en JVM. Le lecteur de badge ne doit plus
 * calculer d'empreinte en se construisant : cela coûtait 700 ms au démarrage du binaire natif.
 */
class LecteurDeBadgeTest {

    @Test
    void leLecteurNeCalculeRienEnSeConstruisant() {
        AtomicInteger calculs = new AtomicInteger();
        Empreintes empreintes = new Empreintes() {
            @Override
            public String empreinte(String motDePasse) {
                calculs.incrementAndGet();
                return super.empreinte(motDePasse);
            }
        };
        RegistreEquipage registre = (RegistreEquipage) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{RegistreEquipage.class}, (proxy, methode, args) -> {
                    throw new UnsupportedOperationException(methode.getName());
                });

        new LecteurDeBadge<>(registre, empreintes);

        assertEquals(0, calculs.get());
    }

    @Test
    void leLeurreALeCoutDUneVraieEmpreinte() {
        assertTrue(LecteurDeBadge.EMPREINTE_LEURRE.startsWith("pbkdf2-sha256$" + Empreintes.ITERATIONS + "$"),
                "même nombre d'itérations qu'un vrai membre : même durée de vérification");
    }
}
