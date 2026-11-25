package de.edameh.anzeige.service;


import de.edameh.anzeige.domain.Anzeige;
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

        return new AnzeigeErstelltResponse(gespeichert.getId());

    }


    /**
     * آگهی‌های عمومی را با فیلترهای انتخاب‌شده دریافت می‌کند.
     * فقط آگهی‌های فعال و حذف‌نشده نمایش داده می‌شوند.
     * آگهی‌های خود کاربر واردشده نیز از نتایج حذف می‌شوند.
     */
    @Transactional(readOnly = true)
    public AnzeigenSeiteResponse oeffentlicheAnzeigen(
            Long benutzerId,
            AnzeigeFilter filter,
            int page,
            int size,
            String sort
    ) {

        // بخش اول: اعتبارسنجی شماره و اندازه‌ی صفحه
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

        // بخش دوم: بررسی و تعیین جهت مرتب‌سازی
        Sort.Direction richtung = switch (sort) {
            case "erstelltAm,asc" -> Sort.Direction.ASC;
            case "erstelltAm,desc" -> Sort.Direction.DESC;
            default -> throw new AnzeigeEingabeException(
                    "sort",
                    "Ungültige Sortierung."
            );
        };

        // مرتب‌سازی دوم بر اساس شناسه، ترتیب نتایج را پایدار می‌کند.
        Sort sortierung = Sort.by(richtung, "erstelltAm")
                .and(Sort.by(richtung, "id"));

        PageRequest pageable = PageRequest.of(page, size, sortierung);

        // بخش سوم: اعتبارسنجی فیلتر جست‌وجو
        if (filter.suchbegriff() != null
                && filter.suchbegriff().length() > 100) {
            throw new AnzeigeEingabeException(
                    "suchbegriff",
                    "Der Suchbegriff darf maximal 100 Zeichen lang sein."
            );
        }

        // بررسی حداکثر طول موقعیت مکانی
        if (filter.standort() != null
                && filter.standort().length() > 120) {
            throw new AnzeigeEingabeException(
                    "standort",
                    "Der Standort darf maximal 120 Zeichen lang sein."
            );
        }

        // شناسه‌ی دسته‌بندی در صورت وجود باید مثبت باشد.
        if (filter.kategorieId() != null
                && filter.kategorieId() <= 0) {
            throw new AnzeigeEingabeException(
                    "kategorieId",
                    "Die Kategorie-ID muss positiv sein."
            );
        }

        // تمام شناسه‌های فناوری باید معتبر و مثبت باشند.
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

        //  تبدیل Entity های دیتابیس به  DTOهای مناسب Frontend
        List<AnzeigeListenEintragResponse> eintraege =
                ergebnis
                .getContent()
                .stream()
                .map(this::alsListenEintrag)
                .toList();

        // بخش هفتم: ساخت پاسخ نهایی همراه با اطلاعات صفحه‌بندی
        return new AnzeigenSeiteResponse(
                eintraege,
                ergebnis.getNumber(),
                ergebnis.getSize(),
                ergebnis.getTotalElements(),
                ergebnis.getTotalPages()
        );
    }


    /*
     یک آگهی را به فرمت قابل نمایش عمومی تبدیل می‌کند.
     * تکنولوژی‌ها و روش‌های کاری به ترتیب مشخصی مرتب می‌شوند.
     */
    private AnzeigeListenEintragResponse alsListenEintrag(Anzeige anzeige) {

        // تکنولوژی‌ها را همراه با ID و نام عمومی آن‌ها آماده می‌کنیم.
        List<TechnologieResponse> technologien = anzeige
                .getTechnologien()
                .stream()
                .sorted(Comparator.comparing(Technologie::getName))
                .map(t -> new TechnologieResponse(t.getId(), t.getName()))
                .toList();

        // روش‌های کاری را مرتب می‌کنیم تا ترتیب آن‌ها در خروجی JSON همیشه مشخص باشد.
        List<Arbeitsweise> arbeitsweisen = anzeige
                .getArbeitsweisen()
                .stream()
                .sorted()
                .toList();

        return new AnzeigeListenEintragResponse(
                anzeige.getId(),
                anzeige.getTitel(),
                kurzbeschreibung(anzeige.getBeschreibung()),
                anzeige.getEigentuemer().getAnzeigename(),
                new KategorieResponse(
                        anzeige.getKategorie().getId(),
                        anzeige.getKategorie().getName()
                ),
                technologien,
                anzeige.getProjektstand(),
                arbeitsweisen,
                anzeige.getStandort(),
                anzeige.getStatus(),
                anzeige.getErstelltAm()
        );
    }

    /**
     * طول توضیحات را به حداکثر ۲۰۰ کاراکتر Unicode محدود می‌کند.
     */
    private String kurzbeschreibung(String beschreibung) {

        // اگر توضیحات کوتاه‌تر از ۲۰۰ کاراکتر باشد، بدون تغییر برمی‌گردانیم.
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














    private String saubereText(String x){

        if ( x == null || x.isBlank() ){
            return null;

        }
return x.strip();

}


}
