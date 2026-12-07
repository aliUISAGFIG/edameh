package de.edameh.unterhaltung.service;

import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.unterhaltung.domain.Unterhaltung;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UnterhaltungZugriffService {

    private final UnterhaltungRepository unterhaltungRepository;
    private final BenutzerRepository benutzerRepository;


    @Transactional(propagation = Propagation.MANDATORY)
    public Unterhaltung ladeUnterhaltungFuerTeilnehmer(
            Long unterhaltungId,
            Long benutzerId
    ) {


        if (benutzerId == null
                || !benutzerRepository.existsById(benutzerId)) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }


        Unterhaltung unterhaltung = unterhaltungRepository
                .findById(unterhaltungId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Unterhaltung nicht gefunden."
                ));


        if (!unterhaltung.istTeilnehmer(benutzerId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Du bist kein Teilnehmer dieser Unterhaltung."
            );
        }

        return unterhaltung;
    }




}
