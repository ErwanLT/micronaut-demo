package fr.eletutour.station.oracula;

/** Le modèle de langage n'a pas répondu : Ollama arrêté, injoignable, trop lent, ou modèle absent. */
public class OracleMuetException extends RuntimeException {

    public OracleMuetException(Throwable cause) {
        super("l'oracle ne répond pas : " + cause.getMessage(), cause);
    }
}
