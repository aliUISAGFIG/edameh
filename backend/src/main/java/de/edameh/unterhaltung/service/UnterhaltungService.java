package de.edameh.unterhaltung.service;

import de.edameh.anzeige.domain.Anzeige;
import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.unterhaltung.domain.Unterhaltung;
import de.edameh.unterhaltung.dto.UnterhaltungStartResponse;
import de.edameh.unterhaltung.exception.AnzeigeNichtVerfuegbarException;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UnterhaltungService {

    private final UnterhaltungRepository unterhaltungRepository;
    private final AnzeigeRepository anzeigeRepository;
    private final BenutzerRepository benutzerRepository;


    public record StartErgebnis(
            UnterhaltungStartResponse response,
            boolean neuErstellt
    ) {
    }


    @Transactional
    public StartErgebnis unterhaltungStarten(
            Long anzeigeId,
            Long benutzerId
    ) {

        if (benutzerId == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        Benutzer interessent = benutzerRepository
                .findById(benutzerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Benutzer nicht mehr vorhanden."
                ));


        Anzeige anzeige = anzeigeRepository
                .findByIdForUpdate(anzeigeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Anzeige nicht gefunden."
                ));

        if (anzeige.getGeloeschtAm() != null
                || anzeige.getStatus() != Anzeigenstatus.ACTIVE) {

            throw new AnzeigeNichtVerfuegbarException();
        }


        if (anzeige.getEigentuemer().getId().equals(benutzerId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Du kannst dich nicht selbst kontaktieren."
            );
        }


        var bestehendeUnterhaltung = unterhaltungRepository
                .findByAnzeige_IdAndInteressent_Id(
                        anzeigeId,
                        benutzerId
                );

        if (bestehendeUnterhaltung.isPresent()) {

            return alsStartErgebnis(
                    bestehendeUnterhaltung.get(),
                    false
            );
        }


        Unterhaltung unterhaltung = new Unterhaltung(
                anzeige,
                interessent
        );

        Unterhaltung gespeichert = unterhaltungRepository
                .saveAndFlush(unterhaltung);

        return alsStartErgebnis(gespeichert, true);
    }


    private StartErgebnis alsStartErgebnis(
            Unterhaltung unterhaltung,
            boolean neuErstellt
    ) {

        var response = new UnterhaltungStartResponse(
                unterhaltung.getId(),
                unterhaltung.getAnzeige().getId()
        );

        return new StartErgebnis(response, neuErstellt);
    }
}