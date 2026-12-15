package fr.eletutour.station.sas.service;

import fr.eletutour.station.noyau.SequenceAllumage;
import fr.eletutour.station.sas.dto.EtatStation;
import fr.eletutour.station.noyau.energie.SourceEnergie;
import fr.eletutour.station.noyau.survie.SupportVie;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

/**
 * Service applicatif : assemble l'état de la station à partir des beans du noyau.
 */
@Singleton
public class StationService {

    private final SequenceAllumage sequence;
    private final SupportVie supportVie;
    private final SourceEnergie sourcePrincipale;
    private final SourceEnergie sourceSecours;

    public StationService(SequenceAllumage sequence,
                          SupportVie supportVie,
                          SourceEnergie sourcePrincipale,
                          @Named("secours") SourceEnergie sourceSecours) {
        this.sequence = sequence;
        this.supportVie = supportVie;
        this.sourcePrincipale = sourcePrincipale;
        this.sourceSecours = sourceSecours;
    }

    public EtatStation etat() {
        return new EtatStation(
                sequence.station().nom(),
                sequence.station().secteur(),
                sequence.station().niveauAlerte(),
                supportVie.estActif(),
                sourcePrincipale.nom(),
                sourcePrincipale.puissanceKw(),
                sourceSecours.nom(),
                sequence.sondesLancees());
    }
}
