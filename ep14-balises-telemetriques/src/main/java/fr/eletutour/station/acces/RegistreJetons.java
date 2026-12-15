package fr.eletutour.station.acces;

import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Le registre des jetons de rafraîchissement (migration {@code V3__jetons_rafraichissement.sql}).
 */
@JdbcRepository(dialect = Dialect.POSTGRES)
public interface RegistreJetons extends CrudRepository<JetonRafraichissement, String> {

    /** Révoque tous les jetons de rafraîchissement d'un membre. */
    @Query("UPDATE jeton_rafraichissement SET revoque = TRUE WHERE identifiant = :identifiant")
    void revoquerTout(String identifiant);

    /** Retire les jetons révoqués, et ceux délivrés avant la limite. Renvoie le nombre de jetons retirés. */
    @Query("DELETE FROM jeton_rafraichissement WHERE revoque OR cree_le < :limite")
    int purger(Instant limite);

    /**
     * Empreinte SHA-256 d'un jeton. Un jeton est déjà long et aléatoire : pas besoin de sel ni de PBKDF2 ici,
     * contrairement à un mot de passe choisi par un humain.
     */
    static String empreinte(String jeton) {
        try {
            byte[] octets = MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(octets);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 fait partie de tout JDK", e);
        }
    }
}
