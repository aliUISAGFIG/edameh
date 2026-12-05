package de.edameh.anzeige;

import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.dto.AnzeigeEingabeRequest;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AnzeigeSchliessenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private AnzeigeService anzeigeService;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private static final LocalDateTime ALTE_ZEIT =
            LocalDateTime.of(2026, 1, 1, 10, 0);

    private Long anzeigeId;
    private Long eigentuemerId;
    private Long fremderId;
    private Long kategorieId;
    private Long technologieId;
    private String titel;

    @BeforeEach
    void vorbreitung() {
        Benutzer eigentuemer = neuerBenutzer();
        Benutzer fremder = neuerBenutzer();

        eigentuemerId = eigentuemer.getId();
        fremderId = fremder.getId();

        var kategorie = kategorieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        var technologie = technologieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        kategorieId = kategorie.getId();
        technologieId = technologie.getId();

        // عنوان یکتا مانع تأثیر داده‌های دیگر روی تست جست‌وجو می‌شود.
        titel = "Schliessen Test " + UUID.randomUUID();

        Anzeige anzeige = new Anzeige(
                eigentuemer,
                kategorie,
                titel,
                "Ich suche Unterstützung für mein Java-Projekt.",
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(Arbeitsweise.REMOTE),
                Set.of(technologie)
        );

        anzeigeId = anzeigeRepository
                .saveAndFlush(anzeige)
                .getId();

        jdbcTemplate.update("""
                        UPDATE anzeigen
                        SET erstellt_am = ?,
                            aktualisiert_am = ?
                        WHERE id = ?
                        """,
                ALTE_ZEIT,
                ALTE_ZEIT,
                anzeigeId
        );

        entityManager.clear();

    }

    @Test
    void eigentuemerKannAnzeigeSchliessen() throws Exception {
        schliessen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        Anzeige anzeige = ladeNeu();

        assertNotNull(anzeige.getGeschlossenAm());

        assertTrue(anzeige.getAktualisiertAm().isAfter(ALTE_ZEIT));

        assertTrue(anzeige.getGeschlossenAm().isAfter(ALTE_ZEIT));

        assertEquals(anzeige.getTitel(), titel);

        assertNull(anzeige.getGeloeschtAm());

        assertEquals(Anzeigenstatus.CLOSED, anzeige.getStatus());

        assertEquals(eigentuemerId, anzeige.getEigentuemer().getId());

    }

    @Test
    void erneutesSchliessenIstIdempotent() throws Exception {

        LocalDateTime geschlossenAm = ALTE_ZEIT.plusDays(5);

        jdbcTemplate.update("""
                        UPDATE anzeigen
                        SET status = 'CLOSED',
                            geschlossen_am = ?,
                            aktualisiert_am = ?
                        WHERE id = ?
                        """,
                geschlossenAm,
                geschlossenAm,
                anzeigeId
        );

        entityManager.clear();

        schliessen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent());

        Anzeige anzeige = ladeNeu();

        assertEquals(Anzeigenstatus.CLOSED, anzeige.getStatus());

        assertEquals(geschlossenAm, anzeige.getGeschlossenAm());

        assertEquals(geschlossenAm, anzeige.getAktualisiertAm()
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fremderBenutzerDarfNichtSchliessen(boolean istTeilnehmer) throws Exception {

        if (istTeilnehmer) {
            erstelleUnterhaltung();
        }
        schliessen(fremderId, anzeigeId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        pruefeAnzeigeUnveraendert();

    }

    @Test
    void gastDarfNichtSchliessen() throws Exception {

        schliessen(null, anzeigeId)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        pruefeAnzeigeUnveraendert();
    }


    @Test
    void fehlenderCsrfTokenWirdAbgelehnt() throws Exception {

        mvc.perform(
                        post(
                                "/api/anzeigen/{id}/schliessen",
                                anzeigeId
                        )
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isForbidden());

        pruefeAnzeigeUnveraendert();
    }

    @Test
    void geloeschteAnzeigeLiefert404() throws Exception {

        jdbcTemplate.update("""
                UPDATE anzeigen
                SET geloescht_am = CURRENT_TIMESTAMP
                WHERE id = ?
                """, anzeigeId);

        entityManager.clear();

        schliessen(eigentuemerId, anzeigeId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        pruefeAnzeigeUnveraendert();
    }

    /// schlissen, der Anzeige muss die Regel der sichtbarkeit ändern,
    ///  ohne dass die kommunikationen und alte nachrichten gelöscht werden
    @Test
    void schliessenBeeinflusstSichtbarkeit()
            throws Exception {

        Long unterhaltungId = erstelleUnterhaltung();

        jdbcTemplate.update("""
                        INSERT INTO nachrichten (
                            unterhaltung_id,
                            absender_id,
                            inhalt,
                            gesendet_am,
                            gelesen
                        )
                        VALUES (?, ?, ?, CURRENT_TIMESTAMP, false)
                        """,
                unterhaltungId,
                fremderId,
                "Dein Projekt klingt interessant."
        );


        mvc.perform(
                        get("/api/anzeigen")
                                .param("suchbegriff", titel)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        schliessen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        // nach dem Close wird von local geheimlicht
        mvc.perform(
                        get("/api/anzeigen")
                                .param("suchbegriff", titel)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));


        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                                .param("status", "CLOSED")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(anzeigeId))
                .andExpect(jsonPath("$.content[0].status")
                        .value("CLOSED"));

        //Eigetumer sieht stetig die infos der Anzeige
        mvc.perform(
                        get("/api/anzeigen/{id}", anzeigeId)
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));


        mvc.perform(get("/api/anzeigen/{id}", anzeigeId))
                .andExpect(status().isUnauthorized());

        //weil unterhaltung
        mvc.perform(
                        get("/api/anzeigen/{id}", anzeigeId)
                                .with(authentication(
                                        anmeldung(fremderId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));


        Integer anzahl = jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM unterhaltungen
                        WHERE id = ?
                        """,
                Integer.class,
                unterhaltungId
        );

        assertEquals(Integer.valueOf(1), anzahl);

        String nachricht = jdbcTemplate.queryForObject("""
                        SELECT inhalt
                        FROM nachrichten
                        WHERE unterhaltung_id = ?
                        """,
                String.class,
                unterhaltungId
        );

        assertEquals(
                "Dein Projekt klingt interessant.",
                nachricht
        );
    }

    @Test
    void gleichzeitigesBearbeitenWirdGesperrt() {

        // داده‌های اولیه باید برای دو Transaction مستقل قابل مشاهده باشند.
        TestTransaction.flagForCommit();
        TestTransaction.end();

        TransactionTemplate erstetransaktion =
                new TransactionTemplate(transactionManager);

        TransactionTemplate zweiteTransaktion =
                new TransactionTemplate(transactionManager);

        zweiteTransaktion.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );

        zweiteTransaktion.setTimeout(5);

        AnzeigeEingabeRequest request = new AnzeigeEingabeRequest(
                "Neuer Projekttitel",
                "Ich suche Unterstützung für mein Java-Projekt.",
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                kategorieId,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(Arbeitsweise.REMOTE),
                null,
                null,
                Set.of(technologieId),
                null,
                null
        );

        try {
            erstetransaktion.executeWithoutResult(_ -> {

                // Transaction اول آگهی را قفل می‌کند و می‌بندد
                anzeigeService.anzeigeSchliessen(
                        anzeigeId,
                        eigentuemerId
                );

                // Transaction دوم پیش از آزاد شدن قفل تلاش به ویرایش می‌کند.
                RuntimeException fehler = assertThrows(
                        RuntimeException.class,
                        () -> zweiteTransaktion.executeWithoutResult(_ -> {

                            jdbcTemplate.execute(
                                    "SET LOCAL lock_timeout = '500ms'"
                            );

                            anzeigeService.anzeigeBearbeiten(
                                    anzeigeId,
                                    eigentuemerId,
                                    request
                            );
                        })
                );

                SQLException ursache = assertInstanceOf(
                        SQLException.class,
                        NestedExceptionUtils.getMostSpecificCause(fehler)
                );

                // کد PostgreSQL برای در دسترس نبودن قفل.
                assertEquals("55P03", ursache.getSQLState());
            });

            // بعد از Commit و آزاد شدن قفل، ویرایش باید موفق باشد.
            anzeigeService.anzeigeBearbeiten(
                    anzeigeId,
                    eigentuemerId,
                    request
            );

            String gespeicherterStatus = jdbcTemplate.queryForObject(
                    "SELECT status FROM anzeigen WHERE id = ?",
                    String.class,
                    anzeigeId
            );

            String gespeicherterTitel = jdbcTemplate.queryForObject(
                    "SELECT titel FROM anzeigen WHERE id = ?",
                    String.class,
                    anzeigeId
            );

            assertEquals("CLOSED", gespeicherterStatus);
            assertEquals("Neuer Projekttitel", gespeicherterTitel);

        } finally {

            // چون این تست Commit واقعی دارد، داده‌ها را دستی پاک می‌کنیم.
            erstetransaktion.executeWithoutResult(_ -> {

                jdbcTemplate.update(
                        "DELETE FROM anzeige_technologien WHERE anzeige_id = ?",
                        anzeigeId
                );

                jdbcTemplate.update(
                        "DELETE FROM anzeige_arbeitsweisen WHERE anzeige_id = ?",
                        anzeigeId
                );

                jdbcTemplate.update(
                        "DELETE FROM anzeigen WHERE id = ?",
                        anzeigeId
                );

                jdbcTemplate.update(
                        "DELETE FROM benutzer WHERE id IN (?, ?)",
                        eigentuemerId,
                        fremderId
                );
            });
        }
    }


    private Benutzer neuerBenutzer() {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "schliessen-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "SchliessenTester"
                )
        );
    }

    private Long erstelleUnterhaltung() {

        return jdbcTemplate.queryForObject("""
                        INSERT INTO unterhaltungen (
                            anzeige_id,
                            eigentuemer_id,
                            interessent_id,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        RETURNING id
                        """,
                Long.class,
                anzeigeId,
                eigentuemerId,
                fremderId
        );
    }


    //Anzeige schliessen mit einem gültige Csrf
    private ResultActions schliessen(
            Long benutzerId,
            Long id
    ) throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        var anfrage = post(
                "/api/anzeigen/{id}/schliessen",
                id
        )
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue());

        if (benutzerId != null) {
            anfrage.with(authentication(
                    anmeldung(benutzerId)
            ));
        }

        return mvc.perform(anfrage);
    }

    private UsernamePasswordAuthenticationToken anmeldung(Long id) {

        return UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(id),
                null,
                List.of()
        );
    }

    private Anzeige ladeNeu() {

        entityManager.flush();
        entityManager.clear();

        return anzeigeRepository.findById(anzeigeId)
                .orElseThrow();
    }

    private void pruefeAnzeigeUnveraendert() {

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM anzeigen WHERE id = ?",
                String.class,
                anzeigeId
        );

        LocalDateTime geschlossenAm = jdbcTemplate.queryForObject(
                "SELECT geschlossen_am FROM anzeigen WHERE id = ?",
                LocalDateTime.class,
                anzeigeId
        );

        assertEquals("ACTIVE", status);
        assertNull(geschlossenAm);
    }


}
