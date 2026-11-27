package de.edameh.anzeige.repository;

import de.edameh.anzeige.domain.Anzeige;
import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.dto.AnzeigeFilter;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class AnzeigeSpecifications {

    private AnzeigeSpecifications() {
    }

    public static Specification<Anzeige> oeffentlich(
            Long benutzerId,
            AnzeigeFilter filter
    ) {
        return (root, query, cb) -> {


            List<Predicate> bedingungen = new ArrayList<>();

            bedingungen.add(
                    cb.equal(root.get("status"), Anzeigenstatus.ACTIVE)
            );

            bedingungen.add(
                    cb.isNull(root.get("geloeschtAm"))
            );

            // آگهی‌های خود کاربر واردشده نمایش داده نمی‌شوند.
            if (benutzerId != null) {
                bedingungen.add(
                        cb.notEqual(
                                root.get("eigentuemer").get("id"),
                                benutzerId
                        )
                );
            }

            // جست‌وجو در عنوان یا توضیحات
            if (hatText(filter.suchbegriff())) {
                String muster = suchmuster(filter.suchbegriff());

                bedingungen.add(
                        cb.or(
                                cb.like(
                                        cb.lower(root.get("titel")),
                                        muster,
                                        '!'
                                ),
                                cb.like(
                                        cb.lower(root.get("beschreibung")),
                                        muster,
                                        '!'
                                )
                        )
                );
            }

            // فیلتر دسته‌بندی
            if (filter.kategorieId() != null) {
                bedingungen.add(
                        cb.equal(
                                root.get("kategorie").get("id"),
                                filter.kategorieId()
                        )
                );
            }

            // فیلتر متنی موقعیت مکانی
            if (hatText(filter.standort())) {
                bedingungen.add(
                        cb.like(
                                cb.lower(root.get("standort")),
                                suchmuster(filter.standort()),
                                '!'
                        )
                );
            }

            // بررسی وجود روش همکاری انتخاب‌شده
            if (filter.arbeitsweise() != null) {
                bedingungen.add(
                        hatArbeitsweise(
                                root, query, cb, filter.arbeitsweise()
                        )
                );
            }

            // هر فناوری انتخاب‌شده باید در آگهی وجود داشته باشد.
            for (Long technologieId :
                    new LinkedHashSet<>(filter.technologieIds())) {

                bedingungen.add(
                        hatTechnologie(root, query, cb, technologieId)
                );
            }

            return cb.and(bedingungen.toArray(Predicate[]::new));
        };
    }

    public static Specification<Anzeige> meine(
            Long benutzerId,
            Anzeigenstatus status
    ){
        return (root, query, cb) -> {

            List<Predicate> bedingungen = new ArrayList<>();

            // فقط آگهی‌های متعلق به کاربر فعلی.
            bedingungen.add(
                    cb.equal(
                            root.get("eigentuemer").get("id"),
                            benutzerId
                    )
            );

            // آگهی‌های حذف‌شده نباید نمایش داده شوند.
            bedingungen.add(
                    cb.isNull(root.get("geloeschtAm"))
            );

            // در صورت انتخاب وضعیت، آن را به فیلتر اضافه می‌کنیم.
            if (status != null) {
                bedingungen.add(
                        cb.equal(root.get("status"), status)
                );
            }

            return cb.and(bedingungen.toArray(Predicate[]::new));
        };

    }


    private static Predicate hatArbeitsweise(
            Root<Anzeige> root,
            CriteriaQuery<?> query,
            CriteriaBuilder cb,
            Arbeitsweise arbeitsweise
    ) {
        // زیرپرس‌وجو را به آگهی اصلی مرتبط می‌کنیم.
        var unterabfrage = query.subquery(Long.class);
        var korrelierteAnzeige = unterabfrage.correlate(root);
        var arbeitsweisen = korrelierteAnzeige.join("arbeitsweisen");

        unterabfrage.select(cb.literal(1L))
                .where(cb.equal(arbeitsweisen, arbeitsweise));

        return cb.exists(unterabfrage);
    }

    /**
     * بررسی می‌کند که یک فناوری مشخص به آگهی متصل باشد.
     * این متد برای هر شناسه‌ی انتخاب‌شده استفاده می‌شود.
     */
    private static Predicate hatTechnologie(
            Root<Anzeige> root,
            CriteriaQuery<?> query,
            CriteriaBuilder cb,
            Long technologieId
    ) {
        // وجود فناوری را در ارتباط‌های همان آگهی بررسی می‌کنیم.
        var unterabfrage = query.subquery(Long.class);
        var korrelierteAnzeige = unterabfrage.correlate(root);
        var technologien = korrelierteAnzeige.join("technologien");

        unterabfrage.select(cb.literal(1L))
                .where(
                        cb.equal(technologien.get("id"), technologieId)
                );

        return cb.exists(unterabfrage);
    }

    /**
     * بررسی می‌کند که یک متن دارای محتوای واقعی باشد.
     */
    private static boolean hatText(String text) {
        return text != null && !text.isBlank();
    }

    /**
     * متن را برای جست‌وجوی LIKE آماده می‌کند.
     * کاراکترهای ویژه به‌صورت متن عادی جست‌وجو می‌شوند.
     */
    private static String suchmuster(String text) {
        String wert = text.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");

        return "%" + wert + "%";
    }
}






