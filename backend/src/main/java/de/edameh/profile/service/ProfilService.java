package de.edameh.profile.service;


import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.profile.dto.OeffentlichesProfilResponse;
import de.edameh.profile.exception.ProfilEingabeException;
import de.edameh.profile.domain.Profil;
import de.edameh.profile.dto.EigenesProfilResponse;
import de.edameh.profile.dto.ProfilEingabeRequest;
import de.edameh.profile.repository.ProfilRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.dto.TechnologieResponse;
import de.edameh.technologie.repository.TechnologieRepository;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ProfilService {

    private final ProfilRepository profilRepository;
    private final AnzeigeRepository anzeigeRepository;
    private final TechnologieRepository technologieRepository;
    private final UnterhaltungRepository unterhaltungRepository;


    @Transactional(readOnly = true)
    public EigenesProfilResponse eigenesProfil(Long benutzerId) {

        Profil profil = suchProfil(benutzerId);

        return new EigenesProfilResponse(
                profil.getBenutzer().getId(),
                profil.getBenutzer().getAnzeigename(),
                profil.getUeberMich(),
                profil.getStandort(),
                profil.getArbeitsweise(),
                profil.getGithubLink(),
                profil.getLinkedinLink(),
                alsTechnologieResponses(profil),
                berechneStatistik(profil)
        );
    }

    @Transactional
    public void eigenesProfilBearbeiten(
            Long benutzerId,
            ProfilEingabeRequest request
    ) {

        Profil profile =
                profilRepository.findByBenutzerIdForUpdate(benutzerId)
                        .orElseThrow(() ->

                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Das angemeldete benuter konnte nicht gefunden werden"
                                ));

        Set<Technologie> technologien = ladeTechnologien(request.technologieIds());

        profile.getBenutzer().anzeigenameAendern(request.anzeigename());

        profile.bearbeiten(
                request.ueberMich(),
                request.standort(),
                request.arbeitsweise(),
                request.githubLink(),
                request.linkedinLink(),
                technologien
        );

    }

    @Transactional(readOnly = true)
    public OeffentlichesProfilResponse oeffentlichesProfil(Long benuttzerId) {

        Profil profil = suchProfil(benuttzerId);

        return new OeffentlichesProfilResponse(
                profil.getBenutzer().getId(),
                profil.getBenutzer().getAnzeigename(),
                profil.getUeberMich(),
                profil.getStandort(),
                profil.getArbeitsweise(),
                profil.getGithubLink(),
                profil.getLinkedinLink(),
                alsTechnologieResponses(profil)
        );

    }

    //-------------------------------------------------Hilfsmethoden--------------------------------------------------------
    private Set<Technologie> ladeTechnologien(
            List<Long> technologieIds
    ) {

        Set<Long> eindeutigeIds =
                new HashSet<>(technologieIds);

        if (eindeutigeIds.size() != technologieIds.size()) {

            throw new ProfilEingabeException(
                    "technologieIds",
                    "Technologien dürfen nicht mehrfach ausgewählt werden."
            );
        }

        if (eindeutigeIds.isEmpty()) {
            return Set.of();
        }

        List<Technologie> technologien =
                technologieRepository.findAllById(eindeutigeIds);

        if (technologien.size() != eindeutigeIds.size()) {

            throw new ProfilEingabeException(
                    "technologieIds",
                    "Mindestens eine Technologie wurde nicht gefunden."
            );
        }

        return Set.copyOf(technologien);
    }


    private EigenesProfilResponse.StatistikResponse berechneStatistik(Profil profil) {

        Long benutzerId = profil.getBenutzer().getId();

        long anzahlAnzeigen =
                anzeigeRepository.countByEigentuemer_IdAndStatusAndGeloeschtAmIsNull(benutzerId, Anzeigenstatus.ACTIVE);

        long anzahlUnterhaltungen
                = unterhaltungRepository.zaehleUnterhaltungen(benutzerId);

        return new EigenesProfilResponse.StatistikResponse(
                anzahlAnzeigen,
                anzahlUnterhaltungen,
                profil.getBenutzer().getErstelltAm().toLocalDate());
    }


    private List<TechnologieResponse> alsTechnologieResponses(Profil profil) {

        return profil.getTechnologien().stream()
                .sorted(Comparator.comparing(Technologie::getName))
                .map(techno -> new TechnologieResponse(
                        techno.getId(),
                        techno.getName()

                )).toList();


    }

    private Profil suchProfil(Long benutzerId) {

        return profilRepository.findByBenutzer_Id(benutzerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Profil nicht gefunden."
                ));
    }


}
