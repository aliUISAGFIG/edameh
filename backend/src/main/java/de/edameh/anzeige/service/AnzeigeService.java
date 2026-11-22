package de.edameh.anzeige.service;


import de.edameh.anzeige.domain.Anzeige;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.dto.AnzeigeErstellenRequest;
import de.edameh.anzeige.dto.AnzeigeErstelltResponse;
import de.edameh.anzeige.exception.AnzeigeEingabeException;
import de.edameh.anzeige.repository.AnzeigeRepository;

import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.domain.Kategorie;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.repository.TechnologieRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AnzeigeService {

    private final BenutzerRepository benutzerRepository;
    private final KategorieRepository kategorieRepository;
    private final TechnologieRepository technologieRepository;
    private final  AnzeigeRepository anzeigeRepository;



    @Transactional
    public AnzeigeErstelltResponse anzeigeerstellen(
            Long benutzerId,
            AnzeigeErstellenRequest request
    ) {
        Benutzer eigentuemer = benutzerRepository.findById(benutzerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Benutzer nicht mehr vorhanden."));

        Kategorie kategorie = kategorieRepository.
                findById(request.kategorieId())
                .orElseThrow(() -> new AnzeigeEingabeException(
                "kategorieId",
                "Kategorie nicht gefunden."
        ));

        //Alle Nachgefragte technologie aus database lesen
        List<Technologie> technologien  =
                technologieRepository.findAllById(
                request.technologieIds());

        // اگر حتی یکی از شناسه‌ها وجود نداشته باشد، درخواست نامعتبر است.
        if (technologien.size() != request.technologieIds().size()) {
            throw new AnzeigeEingabeException(
                    "technologieIds",
                    "Mindestens eine Technologie wurde nicht gefunden."
            );
        }

        String standort = saubereText(request.standort());

        boolean istStandortErforderlich = request.arbeitsweisen().contains(Arbeitsweise.HYBRID) ||
                                          request.arbeitsweisen().contains(Arbeitsweise.VOR_ORT);

        if (istStandortErforderlich && standort == null) {
            throw new AnzeigeEingabeException(
                    "standort",
                    "Standort ist für diese Arbeitsweise erforderlich."
            );
        }

        Anzeige anzeige = new Anzeige(
                eigentuemer,
                kategorie,
                request.titel(),
                request.beschreibung(),
                request.anzeigentyp(),
                request.projektstand(),
                request.arbeitsweisen(),
                Set.copyOf(technologien),
                standort,
                saubereText(request.projektlink())
        );
        Anzeige gespeichert = anzeigeRepository.saveAndFlush(anzeige);

        return new  AnzeigeErstelltResponse(gespeichert.getId());

    }













private String saubereText(String x){

        if ( x == null || x.isBlank() ){
            return null;

        }
return x.strip();

}


}
