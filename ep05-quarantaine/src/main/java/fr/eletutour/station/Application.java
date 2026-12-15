package fr.eletutour.station;

import io.micronaut.runtime.Micronaut;

/**
 * Point d'entrée de la Station AOT-1.
 * <p>
 * Le serveur HTTP démarre (Netty) : le sas d'amarrage est ouvert.
 */
public class Application {

    public static void main(String[] args) {
        Micronaut.run(Application.class, args);
    }
}
