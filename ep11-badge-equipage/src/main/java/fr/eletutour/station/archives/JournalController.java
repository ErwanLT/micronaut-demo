package fr.eletutour.station.archives;

import fr.eletutour.station.badge.Roles;
import fr.eletutour.station.tampon.ConsultationJournal;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.http.annotation.Status;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.annotation.Secured;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

/**
 * La salle des registres : consulter le journal de bord, ou y ajouter une note.
 * <p>
 * JDBC bloque en attendant la base : comme pour le client HTTP (ép. 7), on quitte la boucle d'événements.
 */
@Secured(Roles.EQUIPAGE)
@SecurityRequirement(name = "badge")
@Controller("/archives/journal")
@ExecuteOn(TaskExecutors.BLOCKING)
@Tag(name = "Archives", description = "Le journal de bord de la station")
public class JournalController {

    private final JournalDeBordRepository journal;
    private final ConsultationJournal consultation;
    private final ArchivisteDeBord archiviste;

    public JournalController(JournalDeBordRepository journal, ConsultationJournal consultation,
                             ArchivisteDeBord archiviste) {
        this.journal = journal;
        this.consultation = consultation;
        this.archiviste = archiviste;
    }

    @Get
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    @ApiResponse(responseCode = "403", description = "Badge valide, mais sans le rôle requis")
    @Operation(summary = "Lire le journal",
            description = "Une rubrique entière (servie par la mémoire tampon), ou les 20 dernières entrées.")
    public List<EntreeJournal> lire(@QueryValue @Nullable CategorieJournal categorie) {
        return categorie == null
                ? journal.findTop20OrderByHorodatageDesc()
                : consultation.rubrique(categorie);
    }

    @Post
    @ApiResponse(responseCode = "401", description = "Badge absent ou refusé")
    @ApiResponse(responseCode = "403", description = "Badge valide, mais sans le rôle requis")
    @Status(HttpStatus.CREATED)
    @Operation(summary = "Écrire une note d'équipage")
    public EntreeJournal ecrire(@Body @Valid NoteEquipage note) {
        return archiviste.consigner(CategorieJournal.EQUIPAGE, note.message());
    }
}
