package fr.eletutour.station.badge;

import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.util.Arrays;
import java.util.List;

/**
 * Un membre d'équipage tel que l'archive le connaît : son identifiant, l'empreinte de son mot de passe et ses rôles.
 */
@MappedEntity("membre_equipage")
public record MembreEquipage(@Id String identifiant, String empreinte, String roles) {

    public List<String> listeRoles() {
        return Arrays.stream(roles.split(",")).map(String::trim).toList();
    }
}
