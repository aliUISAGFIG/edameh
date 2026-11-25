package de.edameh.anzeige;

import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.domain.Kategorie;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.repository.TechnologieRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class AnzeigeListeIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate template;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;


    @Test
    @Transactional
    void gastSiehtNurSichtbareAnzeigen() throws Exception {

        Long vorher = template.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM anzeigen
                        WHERE status = 'ACTIVE'
                          AND geloescht_am IS NULL
                        """,
                Long.class
        );

        Benutzer eigentuemer = benutzerRepository.saveAndFlush(
                new Benutzer(
                        "liste-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "ListenTester"
                )
        );

        Anzeige aktiv = anzeigeErsteller(eigentuemer);
        Anzeige geschlossen = anzeigeErsteller(eigentuemer);
        Anzeige geloescht = anzeigeErsteller(eigentuemer);

        // Eine Anzeige schließen und eine weich löschen.
        template.update(
                "UPDATE anzeigen SET status = 'CLOSED' WHERE id = ?",
                geschlossen.getId()
        );

        template.update(
                "UPDATE anzeigen SET geloescht_am = CURRENT_TIMESTAMP WHERE id = ?",
                geloescht.getId()
        );

        // Öffentliche Liste ohne Session abrufen.
        mvc.perform(
                        get("/api/anzeigen")
                                .param("page", "0")
                                .param("size", "50")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(vorher + 1));

    }

    @Test
    void ungueltigePaginierungWirdAbgelehnt() throws Exception {


        mvc.perform(get("/api/anzeigen").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.size").exists());


        mvc.perform(get("/api/anzeigen").param("sort", "titel,desc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.sort").exists());


        mvc.perform(get("/api/anzeigen").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.page").exists());
    }

    @Test
    @Transactional
    void mehrereTechnologienMuessenAlleVorhandenSein() throws Exception {

        // صاحب آگهی و اطلاعات کاتالوگ را آماده می‌کنیم.
        Benutzer eigentuemer = benutzerRepository.saveAndFlush(
                new Benutzer(
                        "filter-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "FilterTester"
                )
        );

        var kategorie = kategorieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        var katalog = technologieRepository.findAllByOrderByNameAsc();

        Technologie java = katalog.stream()
                .filter(t -> "Java".equals(t.getName()))
                .findFirst()
                .orElseThrow();

        Technologie spring = katalog.stream()
                .filter(t -> "Spring Boot".equals(t.getName()))
                .findFirst()
                .orElseThrow();

        // عبارت یکتا مانع تداخل این تست با آگهی‌های دیگر می‌شود.
        String suchbegriff = "filter-" + UUID.randomUUID();

        // آگهی اول هر دو فناوری را دارد.
        Anzeige beide = new Anzeige(
                eigentuemer,
                kategorie,
                suchbegriff + " Backend",
                "Dieses Projekt verwendet Java und Spring Boot.",
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(Arbeitsweise.REMOTE),
                Set.of(java, spring)
        );

        // آگهی دوم فقط فناوری Java را دارد.
        Anzeige nurJava = new Anzeige(
                eigentuemer,
                kategorie,
                suchbegriff + " Java",
                "Dieses Projekt verwendet ausschließlich Java.",
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(Arbeitsweise.REMOTE),
                Set.of(java)
        );

        anzeigeRepository.saveAndFlush(beide);
        anzeigeRepository.saveAndFlush(nurJava);

        // هر دو فناوری را درخواست می‌کنیم؛ فقط یک نتیجه مجاز است.
        mvc.perform(
                        get("/api/anzeigen")
                                .param("suchbegriff", suchbegriff)
                                .param(
                                        "technologieIds",
                                        java.getId() + "," + spring.getId()
                                )
                                .param("size", "1")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(beide.getId()));
    }

    @Test
    @Transactional
    void kombinierteFilterWerdenKorrektAngewendet() throws Exception {

        Benutzer eigentuemer = benutzerRepository.saveAndFlush(
                new Benutzer(
                        "filter-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "FilterTester"
                )
        );

        var kategorien = kategorieRepository.findAllByOrderByNameAsc();
        Kategorie kategorie = kategorien.getFirst();
        Kategorie andereKategorie = kategorien.get(1);


        var technologien = technologieRepository.findAllByOrderByNameAsc();
        Technologie technologie = technologien.getFirst();
        Technologie andereTechnologie = technologien.get(1);

        String suchtext = "filter-" + UUID.randomUUID();

        //das Richtige Anzeige
        Anzeige passend = speichereFilterAnzeige(
                eigentuemer, kategorie, technologie,
                suchtext, Arbeitsweise.HYBRID, "Dortmund"
        );

        speichereFilterAnzeige(
                eigentuemer, kategorie, technologie,
                suchtext, Arbeitsweise.HYBRID, "Berlin"
        );

        speichereFilterAnzeige(
                eigentuemer, kategorie, technologie,
                suchtext, Arbeitsweise.REMOTE, "Dortmund"
        );

        speichereFilterAnzeige(
                eigentuemer, andereKategorie, technologie,
                suchtext, Arbeitsweise.HYBRID, "Dortmund"
        );

        speichereFilterAnzeige(
                eigentuemer, kategorie, andereTechnologie,
                suchtext, Arbeitsweise.HYBRID, "Dortmund"
        );

        speichereFilterAnzeige(
                eigentuemer, kategorie, technologie,
                "Anderes Projekt", Arbeitsweise.HYBRID, "Dortmund"
        );

        mvc.perform(
                        get("/api/anzeigen")
                                .param("suchbegriff", suchtext.toUpperCase(Locale.ROOT))
                                .param("kategorieId", kategorie.getId().toString())
                                .param("technologieIds", technologie.getId().toString())
                                .param("standort", "dortmund")
                                .param("arbeitsweise", "HYBRID")
                                .param("size", "1")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(passend.getId()));
    }

    /**
     * بررسی می‌کند که مهمان آگهی‌های هر دو کاربر را ببیند،
     * اما کاربر واردشده آگهی خودش را در فهرست عمومی نبیند.
     */
    @Test
    @Transactional
    void angemeldeterBenutzerSiehtKeineEigenenAnzeigen() throws Exception {

        // بخش اول: ایجاد دو کاربر مستقل
        Benutzer benutzerA = benutzerRepository.saveAndFlush(
                new Benutzer(
                        "benutzer-a-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "BenutzerA"
                )
        );

        Benutzer benutzerB = benutzerRepository.saveAndFlush(
                new Benutzer(
                        "benutzer-b-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "BenutzerB"
                )
        );

        var kategorie = kategorieRepository
                .findAllByOrderByNameAsc().getFirst();

        var technologie = technologieRepository
                .findAllByOrderByNameAsc().getFirst();

        String suchtext = "eigentuemer-" + UUID.randomUUID();

        // بخش دوم: برای هر کاربر یک آگهی ایجاد می‌کنیم.
        speichereFilterAnzeige(
                benutzerA, kategorie, technologie,
                suchtext, Arbeitsweise.REMOTE, null
        );

        Anzeige fremdeAnzeige = speichereFilterAnzeige(
                benutzerB, kategorie, technologie,
                suchtext, Arbeitsweise.REMOTE, null
        );

        // بخش سوم: مهمان باید هر دو آگهی را ببیند.
        mvc.perform(
                        get("/api/anzeigen")
                                .param("suchbegriff", suchtext)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        // بخش چهارم: هویت کاربر A را برای درخواست آزمایشی تنظیم می‌کنیم.
        var anmeldung = UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(benutzerA.getId()),
                null,
                List.of()
        );

        // بخش پنجم: کاربر A باید فقط آگهی کاربر B را ببیند.
        mvc.perform(
                        get("/api/anzeigen")
                                .with(authentication(anmeldung))
                                .param("suchbegriff", suchtext)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(fremdeAnzeige.getId()));
    }

    @ParameterizedTest
    @CsvSource({
            "page, abc",
            "size, xyz",
            "kategorieId, abc",
            "technologieIds, '1,abc'",
            "arbeitsweise, INVALID"
    })
    void ungueltigerParametertypWirdAbgelehnt(String parameter, String wert) {

        try {
            mvc.perform(
                            get("/api/anzeigen")
                                    .param(parameter, wert)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code")
                            .value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors." + parameter)
                            .exists());


        } catch (Exception exception) {
            throw new AssertionError(exception);
        }


    }


    private Anzeige anzeigeErsteller(Benutzer eigentuemer) {

        var kategorie = kategorieRepository.findAllByOrderByNameAsc().getFirst();

        var technologie = technologieRepository.findAllByOrderByNameAsc().getFirst();


        Anzeige anzeige =
                new Anzeige(

                        eigentuemer,
                        kategorie,
                        "Backend-Testanzeige",
                        "Diese Anzeige dient einem Integrationstest.",
                        Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                        Projektstand.IN_ENTWICKLUNG,
                        Set.of(Arbeitsweise.REMOTE),
                        Set.of(technologie)
                );

        return anzeigeRepository.saveAndFlush(anzeige);

    }


    private Anzeige speichereFilterAnzeige(
            Benutzer eigentuemer,
            Kategorie kategorie,
            Technologie technologie,
            String suchtext,
            Arbeitsweise arbeitsweise,
            String standort
    ) {

        Anzeige anzeige = new Anzeige(
                eigentuemer,
                kategorie,
                "Anzeige für ein Lernprojekt",
                "Projektbeschreibung: " + suchtext,
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(arbeitsweise),
                Set.of(technologie),
                standort,
                null
        );


        return anzeigeRepository.saveAndFlush(anzeige);
    }


}
