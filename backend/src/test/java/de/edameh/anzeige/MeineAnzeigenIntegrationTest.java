package de.edameh.anzeige;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class MeineAnzeigenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MockMvc mvc;

    private Benutzer eigentuemer;


    private Long ersteAktiveId;
    private Long zweiteAktiveId;
    private Long geschlosseneId;


    @BeforeEach
    void vorbereiten() {

        eigentuemer = neuerBenutzer();

    }

    @Test
    void gastDarfMeineAnzeigenNichtSehen() throws Exception {

        mvc.perform(get("/api/anzeigen/meine"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    @Test
    void benutzerSiehtNurEigeneNichtGeloeschteAnzeigen()
            throws Exception {

        erstelleTestdaten(); //Speichert in eigentümer 3 anzeigen in Repository

        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(anmeldung()))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalPages").value(1))

                .andExpect(jsonPath("$.content[0].id")
                        .value(geschlosseneId))

                .andExpect(jsonPath("$.content[1].id")
                        .value(zweiteAktiveId))

                .andExpect(jsonPath("$.content[2].id")
                        .value(ersteAktiveId))

                .andExpect(jsonPath("$.content[0].status")
                        .value("CLOSED"))

                .andExpect(jsonPath("$.content[1].status")
                        .value("ACTIVE"))

                .andExpect(jsonPath("$.content[0].anzeigename")
                        .doesNotExist())

                .andExpect(jsonPath("$.content[0].arbeitsweisen[0]")
                        .value("REMOTE"))

                .andExpect(jsonPath("$.content[0].technologien.length()")
                        .value(1));
    }

    // mit Filter status = Active muss nur Active Anzeigen zurückgegeben werden
    @Test
    void aktiveAnzeigenFiltern() throws Exception {

        erstelleTestdaten();

        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(anmeldung()))
                                .param("status", "ACTIVE")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id")
                        .value(zweiteAktiveId))
                .andExpect(jsonPath("$.content[1].id")
                        .value(ersteAktiveId));
    }

    @Test
    void paginationFunktioniert() throws Exception {

        erstelleTestdaten();

        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(anmeldung()))
                                .param("page", "1")
                                .param("size", "1")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(zweiteAktiveId));
    }

    @Test
    void benutzerOhneAnzeigenErhaeltLeereSeite()
            throws Exception {

        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(anmeldung()))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    //ungültige Parameter bekommt Standard Exception
    @ParameterizedTest
    @CsvSource({
            "page, -1",
            "page, abc",
            "size, 0",
            "size, 51",
            "size, abc",
            "status, INVALID",
            "sort, 'titel,asc'"
    })
    void ungueltigeParameterWerdenAbgelehnt(
            String parameter,
            String wert
    ) throws Exception {

        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(anmeldung()))
                                .param(parameter, wert)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors." + parameter)
                        .exists());
    }


    private void erstelleTestdaten() {

        Benutzer fremder = neuerBenutzer();

        ersteAktiveId = neueAnzeige(eigentuemer).getId();
        zweiteAktiveId = neueAnzeige(eigentuemer).getId();
        geschlosseneId = neueAnzeige(eigentuemer).getId();

        Long geloeschteAktiveId =
                neueAnzeige(eigentuemer).getId();

        Long geloeschteGeschlosseneId =
                neueAnzeige(eigentuemer).getId();

        neueAnzeige(fremder);

        Long fremdeGeschlosseneId =
                neueAnzeige(fremder).getId();

        // وضعیت‌های مختلف را مستقیماً در دیتابیس ایجاد می‌کنیم.
        schliesseAnzeige(geschlosseneId);
        schliesseAnzeige(geloeschteGeschlosseneId);
        schliesseAnzeige(fremdeGeschlosseneId);

        loescheAnzeige(geloeschteAktiveId);
        loescheAnzeige(geloeschteGeschlosseneId);

        // زمان ایجاد دو آگهی را برابر قرار می‌دهیم
        // تا مرتب‌سازی دوم بر اساس شناسه نیز آزمایش شود.
        LocalDateTime zeit =
                LocalDateTime.of(2026, 1, 1, 10, 0);

        setzeErstellungszeit(ersteAktiveId, zeit);
        setzeErstellungszeit(zweiteAktiveId, zeit);

        setzeErstellungszeit(
                geschlosseneId,
                zeit.plusDays(1)
        );

        // اطلاعات قدیمی Entityها را از Persistence Context پاک می‌کنیم.
        entityManager.clear();
    }


    //Hilfsmethode
    private Benutzer neuerBenutzer() {


        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "meine-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "MeineAnzeigenTester"
                )
        );
    }

    //Hilfsmethode
    private Anzeige neueAnzeige(Benutzer benutzer) {

        var kategorie = kategorieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        var technologie = technologieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        Anzeige anzeige = new Anzeige(
                benutzer,
                kategorie,
                "Java Backend Lernprojekt",
                "Ich suche Unterstützung für mein Java-Projekt.",
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(Arbeitsweise.REMOTE),
                Set.of(technologie)
        );

        return anzeigeRepository.saveAndFlush(anzeige);
    }

    //Hilfsmethode
    private void loescheAnzeige(Long id) {

        jdbcTemplate.update("""
                UPDATE anzeigen
                SET geloescht_am = CURRENT_TIMESTAMP
                WHERE id = ?
                """, id);
    }

    //Hilfsmethode
    private void schliesseAnzeige(Long id) {

        jdbcTemplate.update("""
                UPDATE anzeigen
                SET status = 'CLOSED',
                    geschlossen_am = CURRENT_TIMESTAMP
                WHERE id = ?
                """, id);
    }

    //Hilfsmethode
    private UsernamePasswordAuthenticationToken anmeldung() {

        return UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(eigentuemer.getId()),
                null,
                List.of()
        );
    }

    //Hilfsmethode
    private void setzeErstellungszeit(
            Long id,
            LocalDateTime zeit
    ) {
        jdbcTemplate.update("""
                UPDATE anzeigen
                SET erstellt_am = ?
                WHERE id = ?
                """, zeit, id);
    }


}
