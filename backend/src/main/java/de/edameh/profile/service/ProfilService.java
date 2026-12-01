package de.edameh.profile.service;


import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.profile.domain.Profil;
import de.edameh.profile.dto.EigenesProfilResponse;
import de.edameh.profile.repository.ProfilRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.dto.TechnologieResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProfilService {

    private final ProfilRepository profilRepository;
    private final AnzeigeRepository anzeigeRepository;


    @Transactional(readOnly = true)
    public EigenesProfilResponse eigenesProfil(Long benutzerId) {

        Profil profil = ladeProfil(benutzerId);

        return new EigenesProfilResponse(
                profil.getBenutzer().getId(),
                profil.getBenutzer().getAnzeigename(),
                profil.getUberMich(),
                profil.getStandort(),
                profil.getArbeitsweise(),
                profil.getGithubLink(),
                profil.getLinkedinLink(),
                alsTechnologieResponses(profil),
                berechneStatistik(profil)
        );
    }


    private EigenesProfilResponse.StatistikResponse berechneStatistik(Profil profil) {

        Long benutzerId = profil.getBenutzer().getId();

        long anzahlAnzeigen =
                anzeigeRepository.countByEigentuemer_IdAndStatusAndGeloeschtAmIsNull(benutzerId, Anzeigenstatus.ACTIVE);

        long anzahlUnterhaltungen
                = profilRepository.zaehleUnterhaltungen(benutzerId);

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

    private Profil ladeProfil(Long benutzerId) {

        return profilRepository.findByBenutzer_Id(benutzerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Profil nicht gefunden."
                ));
    }


}
