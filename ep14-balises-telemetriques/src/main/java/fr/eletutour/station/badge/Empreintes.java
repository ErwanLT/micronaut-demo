package fr.eletutour.station.badge;

import jakarta.inject.Singleton;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Empreintes de mots de passe, avec PBKDF2-HMAC-SHA256 du JDK : pas de dépendance supplémentaire.
 * <p>
 * Format : {@code pbkdf2-sha256$<itérations>$<sel en base64>$<empreinte en base64>}. Le nombre d'itérations est
 * rangé avec l'empreinte : on peut l'augmenter plus tard sans invalider les empreintes existantes.
 */
@Singleton
public class Empreintes {

    /** Recommandation OWASP (2023) pour PBKDF2-HMAC-SHA256. */
    static final int ITERATIONS = 600_000;
    private static final String PREFIXE = "pbkdf2-sha256";
    private static final int OCTETS_SEL = 16;
    private static final int BITS_EMPREINTE = 256;

    private final SecureRandom aleatoire = new SecureRandom();

    public String empreinte(String motDePasse) {
        byte[] sel = new byte[OCTETS_SEL];
        aleatoire.nextBytes(sel);
        Base64.Encoder b64 = Base64.getEncoder();
        return String.join("$", PREFIXE, Integer.toString(ITERATIONS),
                b64.encodeToString(sel), b64.encodeToString(pbkdf2(motDePasse, sel, ITERATIONS)));
    }

    public boolean correspond(String motDePasse, String empreinte) {
        String[] parties = empreinte.split("\\$");
        if (parties.length != 4 || !PREFIXE.equals(parties[0])) {
            return false;
        }
        Base64.Decoder b64 = Base64.getDecoder();
        byte[] attendue = b64.decode(parties[3]);
        byte[] calculee = pbkdf2(motDePasse, b64.decode(parties[2]), Integer.parseInt(parties[1]));
        // Comparaison en temps constant : la durée ne trahit pas le nombre d'octets justes.
        return MessageDigest.isEqual(attendue, calculee);
    }

    private static byte[] pbkdf2(String motDePasse, byte[] sel, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(), sel, iterations, BITS_EMPREINTE);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 indisponible", e);
        } finally {
            spec.clearPassword();
        }
    }
}
