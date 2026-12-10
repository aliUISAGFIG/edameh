package de.edameh.nachricht.service;

import de.edameh.benutzer.domain.Benutzer;
import de.edameh.nachricht.domain.Nachricht;
import de.edameh.nachricht.dto.NachrichtEingabeRequest;
import de.edameh.nachricht.dto.NachrichtResponse;
import de.edameh.nachricht.dto.NachrichtenSeiteResponse;
import de.edameh.nachricht.exception.NachrichtenSeiteException;
import de.edameh.nachricht.repository.NachrichtRepository;
import de.edameh.unterhaltung.domain.Unterhaltung;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;
import de.edameh.unterhaltung.service.UnterhaltungZugriffService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NachrichtService {

    private final UnterhaltungZugriffService unterhaltungZugriffService;
    private final NachrichtRepository nachrichtRepository;
    private final UnterhaltungRepository unterhaltungRepository;

    @Transactional(readOnly = true)
    public NachrichtenSeiteResponse nachrichtenLaden(
            Long unterhaltungId,
            Long benutzerId,
            int page,
            int size
    ) {

        unterhaltungZugriffService.ladeUnterhaltungFuerTeilnehmer(unterhaltungId, benutzerId);

        pruefePagination(page, size);

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Direction.DESC,
                        "gesendetAm",
                        "id"
                )
        );

        var nachrichtenSeiten = nachrichtRepository
                .findByUnterhaltung_Id(
                        unterhaltungId,
                         pageable
                );

        var content = nachrichtenSeiten
                .getContent()
                .reversed()
                .stream()
                .map(this::alsNachrichtResponse)
                .toList();


        return new NachrichtenSeiteResponse(
                content,
                nachrichtenSeiten.getNumber(),
                nachrichtenSeiten.getSize(),
                nachrichtenSeiten.getTotalElements(),
                nachrichtenSeiten.getTotalPages()
        );

    }

    @Transactional
    public void nachrichtSenden(
            Long unterhaltungId,
            Long benutzerId,
            NachrichtEingabeRequest request
    ){
        Unterhaltung unterhaltung =
                unterhaltungZugriffService.ladeUnterhaltungFuerTeilnehmer(unterhaltungId, benutzerId);

        Benutzer absender = unterhaltung.getEigentuemer()
                .getId().equals(benutzerId)
                ? unterhaltung.getEigentuemer()
                : unterhaltung.getInteressent();

        // Speichert die neue Nachricht.
        Nachricht gespeicherteNeueNachricht = nachrichtRepository.saveAndFlush(
                new Nachricht(
                        unterhaltung,
                        absender,
                        request.inhalt()
                )
        );

        int aktualisierteZeilen = unterhaltungRepository.aktualisiereLetzteAktivitaet(unterhaltungId, gespeicherteNeueNachricht.getGesendetAm());

        if (aktualisierteZeilen != 1){
            throw new IllegalStateException(
                    "Der Aktivitätszeitpunkt konnte nicht aktualisiert werden."
            );

        }


    }

    @Transactional
    public void nachrichtenAlsGelesenMarkieren(
            Long unterhaltungsId,
            Long benutzerId
    ){

        Unterhaltung unterhaltung =
                unterhaltungZugriffService.ladeUnterhaltungFuerTeilnehmer(unterhaltungsId, benutzerId);

        Long andereTeilnehmerId = unterhaltung.getEigentuemer().
                getId().
                equals(benutzerId) ?
                unterhaltung.getInteressent().getId() :
                unterhaltung.getEigentuemer().getId();

        nachrichtRepository.markiereAlsGelesen(unterhaltungsId , andereTeilnehmerId);
    }

//----------------------------------------------------Hilfsmethoden-----------------------------------------------------


    private void pruefePagination(int page, int size) {

        if (page < 0) {

            throw new NachrichtenSeiteException(
                    "page",
                    "Die Seitennummer darf nicht negativ sein."
            );
        }

        if (size < 1 || size > 100) {

            throw new NachrichtenSeiteException(
                    "size",
                    "Die Seitengröße muss zwischen 1 und 100 liegen."
            );
        }


        if ((long) page * size > Integer.MAX_VALUE) {

            throw new NachrichtenSeiteException(
                    "page",
                    "Die Seitennummer ist zu groß."
            );
        }
    }

    private NachrichtResponse alsNachrichtResponse(
            Nachricht nachricht
    ) {

        return new NachrichtResponse(
                nachricht.getId(),

                new NachrichtResponse.PersonResponse(
                        nachricht.getAbsender().getId(),
                        nachricht.getAbsender().getAnzeigename()
                ),

                nachricht.getInhalt(),
                nachricht.getGesendetAm(),
                nachricht.isGelesen()
        );
    }


}
