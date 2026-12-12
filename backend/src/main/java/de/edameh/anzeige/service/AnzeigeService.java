package de.edameh.anzeige.service;


import de.edameh.anzeige.domain.Anzeige;
import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.dto.*;
import de.edameh.anzeige.exception.AnzeigeEingabeException;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.anzeige.repository.AnzeigeSpecifications;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.domain.Kategorie;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.repository.TechnologieRepository;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import de.edameh.kategorie.dto.KategorieResponse;
import de.edameh.technologie.dto.TechnologieResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AnzeigeService {

    private final BenutzerRepository benutzerRepository;
    private final KategorieRepository kategorieRepository;
    private final TechnologieRepository technologieRepository;
    private final AnzeigeRepository anzeigeRepository;
    private final UnterhaltungRepository unterhaltungRepository;


    @Transactional
    public AnzeigeErstelltResponse anzeigeerstellen(
            Long benutzerId,
            AnzeigeEingabeRequest request
    ) {
        Benutzer eigentuemer = benutzerRepository.findById(benutzerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Benutzer nicht mehr vorhanden."));

        Kategorie kategorie = ladeKategorie(request.kategorieId());

        Set<Technologie> technologien = ladeTechnologien(request.technologieIds());

        String standort = pruefeStandort(request.arbeitsweisen(), request.standort());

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

        return new AnzeigeErstelltResponse(gespeichert.getId());

    }


    /**
     * آگهی‌های عمومی را با فیلترهای انتخاب‌شده دریافت می‌کند.
     * فقط آگهی‌های فعال و حذف‌نشده نمایش داده می‌شوند.
     * آگهی‌های خود کاربر واردشده نیز از نتایج حذف می‌شوند.
     */
    @Transactional(readOnly = true)
    public AnzeigenSeiteResponse<AnzeigeListenEintragResponse> oeffentlicheAnzeigen(
            Long benutzerId,
            AnzeigeFilter filter,
            int page,
            int size,
            String sort
    ) {

        PageRequest pageable = erstellePageRequest(page, size, sort);


        if (filter.suchbegriff() != null
                && filter.suchbegriff().length() > 100) {
            throw new AnzeigeEingabeException(
                    "suchbegriff",
                    "Der Suchbegriff darf maximal 100 Zeichen lang sein."
            );
        }

        if (filter.standort() != null
                && filter.standort().length() > 120) {
            throw new AnzeigeEingabeException(
                    "standort",
                    "Der Standort darf maximal 120 Zeichen lang sein."
            );
        }


        if (filter.kategorieId() != null
                && filter.kategorieId() <= 0) {
            throw new AnzeigeEingabeException(
                    "kategorieId",
                    "Die Kategorie-ID muss positiv sein."
            );
        }


        if (filter.technologieIds().stream()
                .anyMatch(id -> id == null || id <= 0)) {
            throw new AnzeigeEingabeException(
                    "technologieIds",
                    "Technologie-IDs müssen positiv sein."
            );
        }

        // متود oeffentlich نگاه میکنه کدوم اگهی تمام این شرط هارو داره که داخل AnzeigeFilter گذاشتیم
        var specification = AnzeigeSpecifications.oeffentlich(
                benutzerId,
                filter
        );

        //   دریافت نتایج فیلترشده و صفحه‌بندی‌شده از دیتابیس
        Page<Anzeige> ergebnis = anzeigeRepository.findAll(
                specification,
                pageable
        );

        return alsSeiteResponse(ergebnis.map(this::alsListenEintrag));
    }

    @Transactional(readOnly = true)
    public AnzeigeDetailsResponse anzeigeDetails(Long anzeigeId, Long benutzerId) {


        Anzeige anzeige = anzeigeRepository
                .findByIdAndGeloeschtAmIsNull(anzeigeId)    //gibts die Anzeige ?
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Anzeige nicht gefunden."
                ));


        pruefeDetailZugriff(anzeige, benutzerId);

        return alsDetailsResponse(anzeige);

    }

    @Transactional(readOnly = true)
    public AnzeigenSeiteResponse<MeineAnzeigeListenEintragResponse> meineAnzeigen(
            Long benutzerId,
            Anzeigenstatus status,
            int page,
            int size,
            String sort
    ) {

        PageRequest pageRequest = erstellePageRequest(page, size, sort);

        var specification = AnzeigeSpecifications.meine(benutzerId, status);

        Page<Anzeige> ergebniss = anzeigeRepository.findAll(specification, pageRequest);

        return alsSeiteResponse(ergebniss.map(this::alsMeineListenEintrag));

    }

    @Transactional
    public void anzeigeBearbeiten(Long anzeigeId, Long benutzerId, AnzeigeEingabeRequest request) {

        Anzeige anzeige = ladeEigeneAnzeige(anzeigeId, benutzerId);

        Kategorie kategorie = ladeKategorie(request.kategorieId());

        Set<Technologie> technologien =
                ladeTechnologien(request.technologieIds());

        String standort = pruefeStandort(
                request.arbeitsweisen(),
                request.standort()
        );

        anzeige.bearbeiten(kategorie,
                request.titel(),
                request.beschreibung(),
                request.anzeigentyp(),
                request.projektstand(),
                request.arbeitsweisen(),
                technologien,
                standort,
                saubereText(request.projektlink()));
    }

    @Transactional
    public void anzeigeSchliessen(Long anzeigeId, Long benutzerId) {

        Anzeige anzeige = ladeEigeneAnzeige(anzeigeId, benutzerId);

        anzeige.schliessen();

    }

    @Transactional
    public void anzeigeLoeschen(
            Long anzeigeId,
            Long benutzer
    ) {
        Anzeige anzeige = ladeEigeneAnzeige(anzeigeId, benutzer);

        anzeige.loeschen();

    }


    //________________________________________________________________Hilfsmethoden________________________________________________________________________
    private Kategorie ladeKategorie(Long kategorieId) {


        return kategorieRepository.
                findById(kategorieId)
                .orElseThrow(() -> new AnzeigeEingabeException(
                        "kategorieId",
                        "Kategorie nicht gefunden."
                ));

    }

    private Set<Technologie> ladeTechnologien(
            Set<Long> technologieIds
    ) {

        List<Technologie> technologien =
                technologieRepository.findAllById(technologieIds);

        if (technologien.size() != technologieIds.size()) {
            throw new AnzeigeEingabeException(
                    "technologieIds",
                    "Mindestens eine Technologie wurde nicht gefunden."
            );
        }

        return Set.copyOf(technologien);
    }

    private String pruefeStandort(
            Set<Arbeitsweise> arbeitsweisen,
            String standort
    ) {

        String saubererStandort = saubereText(standort);

        boolean istStandortErforderlich =
                arbeitsweisen.contains(Arbeitsweise.HYBRID)
                        || arbeitsweisen.contains(Arbeitsweise.VOR_ORT);

        if (istStandortErforderlich && saubererStandort == null) {
            throw new AnzeigeEingabeException(
                    "standort",
                    "Standort ist für diese Arbeitsweise erforderlich."
            );
        }

        return saubererStandort;
    }


    private void pruefeDetailZugriff(
            Anzeige anzeige,
            Long benutzerId
    ) {


        if (anzeige.getStatus() == Anzeigenstatus.ACTIVE) {
            return;
        }


        if (benutzerId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }


        if (anzeige.getEigentuemer().getId().equals(benutzerId)) {
            return;
        }

        if (unterhaltungRepository.existsByAnzeige_IdAndInteressent_Id(
                anzeige.getId(),
                benutzerId
        )) {
            return;
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Zugriff auf diese Anzeige verweigert."
        );
    }

    /**
     * نتیجه صفحه‌بندی ‌شده را به ساختار پاسخ API تبدیل می‌کند.
     * Hilfsmethode
     */
    private <T> AnzeigenSeiteResponse<T> alsSeiteResponse(
            Page<T> seite
    ) {
        return new AnzeigenSeiteResponse<>(
                seite.getContent(),
                seite.getNumber(),
                seite.getSize(),
                seite.getTotalElements(),
                seite.getTotalPages()
        );
    }

    //schliesst die Anzeige für update (Race Condition) und guckt ob der Anzeige Exsistiert und die recht auf zugeriefkeit
    private Anzeige ladeEigeneAnzeige(
            Long anzeigeId,
            Long benutzerId
    ) {

        if (benutzerId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        Anzeige anzeige = anzeigeRepository
                .findByIdForUpdate(anzeigeId)
                .filter(a -> a.getGeloeschtAm() == null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Anzeige nicht gefunden."
                ));


        if (!anzeige.getEigentuemer().getId().equals(benutzerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nur der Eigentümer darf diese Anzeige ändern."
            );
        }

        return anzeige;
    }


    private PageRequest erstellePageRequest(
            int page,
            int size,
            String sort
    ) {
        if (page < 0) {
            throw new AnzeigeEingabeException(
                    "page",
                    "Die Seitennummer darf nicht negativ sein."
            );
        }

        if (size < 1 || size > 50) {
            throw new AnzeigeEingabeException(
                    "size",
                    "Die Seitengröße muss zwischen 1 und 50 liegen."
            );
        }

        if ((long) page * size > Integer.MAX_VALUE) {

            throw new AnzeigeEingabeException(
                    "page",
                    "Die Seitennummer ist zu groß."
            );
        }

        Sort.Direction richtung = switch (sort) {
            case "erstelltAm,asc" -> Sort.Direction.ASC;
            case "erstelltAm,desc" -> Sort.Direction.DESC;
            default -> throw new AnzeigeEingabeException(
                    "sort",
                    "Ungültige Sortierung."
            );
        };

        // در صورت یکسان بودن زمان ایجاد، شناسه ترتیب را مشخص می‌کند.
        Sort sortierung = Sort.by(richtung, "erstelltAm")
                .and(Sort.by(richtung, "id"));

        return PageRequest.of(page, size, sortierung);
    }


    private MeineAnzeigeListenEintragResponse alsMeineListenEintrag(
            Anzeige anzeige
    ) {
        return new MeineAnzeigeListenEintragResponse(
                anzeige.getId(),
                anzeige.getTitel(),
                kurzbeschreibung(anzeige.getBeschreibung()),
                new KategorieResponse(
                        anzeige.getKategorie().getId(),
                        anzeige.getKategorie().getName()
                ),
                alsTechnologieResponses(anzeige),
                anzeige.getProjektstand(),
                sortierteArbeitsweisen(anzeige),
                anzeige.getStandort(),
                anzeige.getStatus(),
                anzeige.getErstelltAm()
        );
    }


    private AnzeigeListenEintragResponse alsListenEintrag(Anzeige anzeige) {

        return new AnzeigeListenEintragResponse(
                anzeige.getId(),
                anzeige.getTitel(),
                kurzbeschreibung(anzeige.getBeschreibung()),
                anzeige.getEigentuemer().getAnzeigename(),
                new KategorieResponse(
                        anzeige.getKategorie().getId(),
                        anzeige.getKategorie().getName()
                ),
                alsTechnologieResponses(anzeige),
                anzeige.getProjektstand(),
                sortierteArbeitsweisen(anzeige),
                anzeige.getStandort(),
                anzeige.getStatus(),
                anzeige.getErstelltAm()
        );
    }

    private List<TechnologieResponse> alsTechnologieResponses(
            Anzeige anzeige
    ) {
        return anzeige.getTechnologien()
                .stream()
                .sorted(Comparator.comparing(Technologie::getName))
                .map(t -> new TechnologieResponse(
                        t.getId(),
                        t.getName()
                ))
                .toList();
    }

    private List<Arbeitsweise> sortierteArbeitsweisen(
            Anzeige anzeige
    ) {
        return anzeige.getArbeitsweisen()
                .stream()
                .sorted()
                .toList();
    }

    private AnzeigeDetailsResponse alsDetailsResponse(Anzeige anzeige) {

        var eigentuemer = new AnzeigeDetailsResponse
                .EigentuemerResponse(anzeige.getEigentuemer().getId(), anzeige.getEigentuemer().getAnzeigename());

        KategorieResponse kategorie =
                new KategorieResponse(anzeige.getKategorie().getId(), anzeige.getKategorie().getName());

        // روش‌های همکاری را با ترتیب ثابت آماده می‌کنیم.
        List<Arbeitsweise> arbeitsweisen = anzeige
                .getArbeitsweisen()
                .stream()
                .sorted()
                .toList();

        List<TechnologieResponse> technologien = anzeige
                .getTechnologien()
                .stream()
                .sorted(Comparator.comparing(Technologie::getName))
                .map(t -> new TechnologieResponse(
                        t.getId(),
                        t.getName()
                ))
                .toList();


        return new AnzeigeDetailsResponse(anzeige.getId(),
                eigentuemer,
                kategorie,
                anzeige.getTitel(),
                anzeige.getBeschreibung(),
                anzeige.getAnzeigentyp(),
                anzeige.getProjektstand(),
                arbeitsweisen,
                anzeige.getStandort(),
                anzeige.getProjektlink(),
                anzeige.getStatus(),
                technologien,
                anzeige.getErstelltAm(),
                anzeige.getAktualisiertAm()
        );

    }

    private String kurzbeschreibung(String beschreibung) {


        int laenge = beschreibung.codePointCount(
                0, beschreibung.length()
        );

        if (laenge <= 200) {
            return beschreibung;
        }

        // هنگام کوتاه کردن متن، کاراکترهای Unicode را از وسط جدا نمی‌کنیم.
        int ende = beschreibung.offsetByCodePoints(0, 200);
        return beschreibung.substring(0, ende);
    }


    private String saubereText(String x) {

        if (x == null || x.isBlank()) {
            return null;

        }
        return x.strip();

    }


}
