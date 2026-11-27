package de.edameh.anzeige;

import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class AnzeigeErstellenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Test
    void angemeldeterBenutzerKannAnzeigeErstellen() throws Exception {

        String email = "anzeige-api-" + UUID.randomUUID() + "@example.com";

        MockHttpSession session = registriereBenutzer(email);
        Cookie csrf = holeCsrfCookie(session);

        Long kategorie = kategorieRepository.findAllByOrderByNameAsc().getFirst().getId();
        Long technologie = technologieRepository.findAllByOrderByNameAsc().getFirst().getId();

        //eine vorbereitete Json für Anzeige wird erstellt
        String json = anzeigeJson(
                kategorie,
                technologie,
                "\"Dortmund\""
        );

        mvc.perform(
                        post("/api/anzeigen")
                                .session(session)
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        //Kontrollieren ob der benutzer in der Database gespeichert wurde.
        Long anzahl = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM anzeigen a
                        JOIN benutzer b ON b.id = a.eigentuemer_id
                        WHERE b.e_mail = ?
                        """,
                Long.class,
                email
        );

        assertEquals(1L, anzahl);
    }

    @Test
    void gastKannKeineAnzeigeErstellenMitCsrf() throws Exception {

        Cookie csrf = holeCsrfCookie(null);

        mvc.perform(
                        post("/api/anzeigen")
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isUnauthorized());

    }

    @Test
    void hybridOhneStandortWirdAbgelehnt() throws Exception {

        String email = "anzeige-api-" + UUID.randomUUID() + "@example.com";

        MockHttpSession session = registriereBenutzer(email);
        Cookie csrf = holeCsrfCookie(session);

        Long kategorie = kategorieRepository.findAllByOrderByNameAsc().getFirst().getId();
        Long technologie = technologieRepository.findAllByOrderByNameAsc().getFirst().getId();


        String json = anzeigeJson(
                kategorie,
                technologie,
                "null"
        );

        mvc.perform(
                        post("/api/anzeigen")
                                .session(session)
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.standort").exists());



    }

    @Test
    void unbekannteKategorieWirdAbgelehnt() throws Exception {


        String email = "kategorie-test-" + UUID.randomUUID() + "@example.com";

        MockHttpSession session = registriereBenutzer(email);
        Cookie csrf = holeCsrfCookie(session);

        Long technologieId = technologieRepository
                .findAllByOrderByNameAsc().getFirst().getId();


        String json = anzeigeJson(
                Long.MAX_VALUE,
                technologieId,
                "\"Nordkorea\""
        );


        mvc.perform(
                        post("/api/anzeigen")
                                .session(session)
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.kategorieId")
                        .exists());
    }

    @Test
    void unbekannteTechnologieWirdAbgelehnt() throws Exception {


        String email = "technologie-test-" + UUID.randomUUID() + "@example.com";

        MockHttpSession session = registriereBenutzer(email);
        Cookie csrf = holeCsrfCookie(session);

        Long kategorieId = kategorieRepository
                .findAllByOrderByNameAsc().getFirst().getId();

        String json = anzeigeJson(
                kategorieId,
                Long.MAX_VALUE,
                "\"Dortmund\""
        );

        mvc.perform(
                        post("/api/anzeigen")
                                .session(session)
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.technologieIds")
                        .exists());
    }


    @Test
    void zuKurzerTitelWirdAbgelehnt() throws Exception {


        String email = "titel-test-" + UUID.randomUUID() + "@example.com";

        MockHttpSession session = registriereBenutzer(email);
        Cookie csrf = holeCsrfCookie(session);

        Long kategorieId = kategorieRepository
                .findAllByOrderByNameAsc().getFirst().getId();

        Long technologieId = technologieRepository
                .findAllByOrderByNameAsc().getFirst().getId();


        String json = anzeigeJson(
                kategorieId,
                technologieId,
                "\"Dortmund\""
        ).replace(
                "Java Backend Unterstützung gesucht",
                "Hi"
        );

        mvc.perform(
                        post("/api/anzeigen")
                                .session(session)
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.titel")
                        .exists());
    }


    @Test
    void fehlenderCsrfHeaderWirdAbgelehnt() throws Exception {

        // بخش اول: کاربر واردشده و درخواست معتبر را آماده می‌کنیم
        String email = "csrf-anzeige-" + UUID.randomUUID() + "@example.com";

        MockHttpSession session = registriereBenutzer(email);
        Cookie csrf = holeCsrfCookie(session);

        Long kategorieId = kategorieRepository
                .findAllByOrderByNameAsc().getFirst().getId();

        Long technologieId = technologieRepository
                .findAllByOrderByNameAsc().getFirst().getId();

        String json = anzeigeJson(
                kategorieId,
                technologieId,
                "\"Dortmund\""
        );

        // بخش دوم: Cookie را می‌فرستیم اما Header CSRF را عمداً حذف می‌کنیم
        mvc.perform(
                        post("/api/anzeigen")
                                .session(session)
                                .cookie(csrf)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isForbidden());
    }




    @Test
    void fremdeEigentuemerIdWirdAbgelehnt() throws Exception {

        // بخش اول: دو کاربر واقعی در دیتابیس آزمایشی می‌سازیم.
        String opferEmail =
                "opfer-" + UUID.randomUUID() + "@example.com";

        registriereBenutzer(opferEmail);

        Long opferId = benutzerRepository
                .findByeMailIgnoreCase(opferEmail)
                .orElseThrow()
                .getId();

        String angreiferEmail =
                "angreifer-" + UUID.randomUUID() + "@example.com";

        MockHttpSession angreiferSession =
                registriereBenutzer(angreiferEmail);

        Cookie csrf = holeCsrfCookie(angreiferSession);

        // بخش دوم: شناسه‌های معتبر دسته‌بندی و فناوری را می‌گیریم.
        Long kategorieId = kategorieRepository
                .findAllByOrderByNameAsc().getFirst().getId();

        Long technologieId = technologieRepository
                .findAllByOrderByNameAsc().getFirst().getId();

        // بخش سوم: شناسه‌ی مالک دیگری را به JSON اضافه می‌کنیم.
        String json = anzeigeJson(
                kategorieId,
                technologieId,
                "\"Dortmund\""
        ).replace(
                "\"titel\":",
                "\"eigentuemerId\": " + opferId + ", \"titel\":"
        );

        // بخش چهارم: درخواست را با Session شخص حمله‌کننده می‌فرستیم.
        mvc.perform(
                        post("/api/anzeigen")
                                .session(angreiferSession)
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.eigentuemerId")
                        .exists());
    }

    //Hilfer Methode
    private Cookie holeCsrfCookie(MockHttpSession session)
            throws Exception {

        // توکن را از Endpoint واقعی پروژه دریافت می‌کنیم.
        MvcResult result = session == null
                ? mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk()).andReturn()
                : mvc.perform(get("/api/csrf").session(session))
                .andExpect(status().isOk()).andReturn();

        Cookie cookie =
                result.getResponse().getCookie("XSRF-TOKEN");

        assertNotNull(cookie);
        return cookie;
    }
    //Hilfer Methode
    private MockHttpSession registriereBenutzer(String email)
            throws Exception {


        Cookie csrf = holeCsrfCookie(null);

        String json = """
                {
                  "eMail": "%s",
                  "anzeigename": "AnzeigeTester",
                  "passwort": "TestPasswort123",
                  "passwortBestaetigung": "TestPasswort123"
                }
                """.formatted(email);

        MvcResult result = mvc.perform(
                        post("/api/registrierung")
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isCreated())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) result.getRequest().getSession(false);

        assertNotNull(session);
        return session;
    }

    //Hilfer Methode
    private String anzeigeJson(
            Long kategorieId,
            Long technologieId,
            String standortJson
    ) {

        return """
                {
                  "titel": "Java Backend Unterstützung gesucht",
                  "beschreibung": "Ich suche Hilfe für die Entwicklung eines Java-Projekts.",
                  "anzeigentyp": "UNTERSTUETZUNG_GESUCHT",
                  "kategorieId": %d,
                  "projektstand": "IN_ENTWICKLUNG",
                  "arbeitsweisen": ["REMOTE", "HYBRID"],
                  "standort": %s,
                  "projektlink": null,
                  "technologieIds": [%d]
                }
                """.formatted(
                kategorieId,
                standortJson,
                technologieId
        );
    }
}
