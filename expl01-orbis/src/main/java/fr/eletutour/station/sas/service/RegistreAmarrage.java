package fr.eletutour.station.sas.service;

import fr.eletutour.station.archives.ArchivisteDeBord;
import fr.eletutour.station.archives.CategorieJournal;
import fr.eletutour.station.sas.dto.Amarrage;
import fr.eletutour.station.sas.dto.DemandeAmarrage;
import io.micronaut.context.annotation.Property;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Le registre des quais : qui est amarré, et où. Les quais restent en mémoire ; chaque arrivée et chaque départ
 * est consigné dans les archives (ép. 9).
 */
@Singleton
public class RegistreAmarrage {

    private final Clock horloge;
    private final int nombreQuais;
    private final ArchivisteDeBord archiviste;
    private final List<Amarrage> amarrages = new ArrayList<>();

    public RegistreAmarrage(Clock horloge, @Property(name = "station.sas.quais") int nombreQuais,
                            ArchivisteDeBord archiviste) {
        this.horloge = horloge;
        this.nombreQuais = nombreQuais;
        this.archiviste = archiviste;
    }

    /** Attribue le premier quai libre. Synchronisé : deux vaisseaux ne doivent pas recevoir le même quai. */
    public synchronized Amarrage amarrer(DemandeAmarrage demande) {
        if (trouver(demande.immatriculation()).isPresent()) {
            throw new AmarrageRefuseException(demande.immatriculation(),
                    "le vaisseau " + demande.immatriculation() + " est déjà amarré");
        }
        int quai = IntStream.rangeClosed(1, nombreQuais)
                .filter(numero -> amarrages.stream().noneMatch(a -> a.quai() == numero))
                .findFirst()
                .orElseThrow(() -> new AmarrageRefuseException(demande.immatriculation(),
                        "aucun quai libre sur les " + nombreQuais + " de la station"));
        Amarrage amarrage = new Amarrage(quai, demande.immatriculation(), demande.nomVaisseau(),
                demande.equipage(), Instant.now(horloge));
        amarrages.add(amarrage);
        archiviste.consigner(CategorieJournal.AMARRAGE,
                amarrage.immatriculation() + " (" + amarrage.nomVaisseau() + ") amarré au quai " + quai);
        return amarrage;
    }

    /** Libère le quai du vaisseau. Renvoie false si le vaisseau n'était pas amarré. */
    public synchronized boolean liberer(String immatriculation) {
        Optional<Amarrage> amarrage = trouver(immatriculation);
        amarrage.ifPresent(a -> {
            amarrages.remove(a);
            archiviste.consigner(CategorieJournal.AMARRAGE, immatriculation + " a quitté le quai " + a.quai());
        });
        return amarrage.isPresent();
    }

    public synchronized List<Amarrage> amarrages() {
        return amarrages.stream().sorted(Comparator.comparingInt(Amarrage::quai)).toList();
    }

    private Optional<Amarrage> trouver(String immatriculation) {
        return amarrages.stream().filter(a -> a.immatriculation().equals(immatriculation)).findFirst();
    }
}
