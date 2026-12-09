package de.edameh.unterhaltung;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.nachricht.domain.Nachricht;
import de.edameh.nachricht.dto.NachrichtEingabeRequest;
import de.edameh.nachricht.repository.NachrichtRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import de.edameh.unterhaltung.service.UnterhaltungService;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class UnterhaltungStartenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private UnterhaltungService unterhaltungService;

    @Autowired
    private AnzeigeService anzeigeService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private NachrichtRepository nachrichtRepository;

    private Long eigentuemerId;
    private Long interessentId;
    private Long weitererInteressentId;
    private Long anzeigeId;

    private static final String ERSTE_NACHRICHT =
            "Hallo, ich interessiere mich für dein Projekt.";

    @BeforeEach
    void vorbereiten() {

        TransactionTemplate transaktion =
                new TransactionTemplate(transactionManager);

        transaktion.executeWithoutResult(status -> {

            Benutzer eigentuemer = neuerBenutzer();
            Benutzer interessent = neuerBenutzer();
            Benutzer weitererInteressent = neuerBenutzer();

            eigentuemerId = eigentuemer.getId();
            interessentId = interessent.getId();
            weitererInteressentId = weitererInteressent.getId();

            var kategorie = kategorieRepository
                    .findAllByOrderByNameAsc()
                    .getFirst();

            var technologie = technologieRepository
                    .findAllByOrderByNameAsc()
                    .getFirst();

            Anzeige anzeige = new Anzeige(
                    eigentuemer,
                    kategorie,
                    "Java Backend Lernprojekt",
                    "Ich suche Unterstützung für mein Java-Projekt.",
                    Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                    Projektstand.IN_ENTWICKLUNG,
                    Set.of(Arbeitsweise.REMOTE),
                    Set.of(technologie)
            );

            anzeigeId = anzeigeRepository
                    .saveAndFlush(anzeige)
                    .getId();
        });
    }

    @Test
    void neueUnterhaltungErhaelt201() throws Exception {

        starten(interessentId, anzeigeId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.anzeigeId")
                        .value(anzeigeId))
                .andExpect(jsonPath("$.neuErstellt")
                        .doesNotHaveJsonPath());

        assertEquals(1L, anzahlUnterhaltungen());

        Long gespeicherterEigentuemer =
                jdbcTemplate.queryForObject("""
                        SELECT eigentuemer_id
                        FROM unterhaltungen
                        WHERE anzeige_id = ?
                        """,
                        Long.class,
                        anzeigeId
                );

        Long gespeicherterInteressent =
                jdbcTemplate.queryForObject("""
                        SELECT interessent_id
                        FROM unterhaltungen
                        WHERE anzeige_id = ?
                        """,
                        Long.class,
                        anzeigeId
                );

        assertEquals(eigentuemerId, gespeicherterEigentuemer);
        assertEquals(interessentId, gespeicherterInteressent);

        assertEquals(1L, anzahlNachrichten());

        Long unterhaltungId = unterhaltungId(interessentId);

        String inhalt = jdbcTemplate.queryForObject("""
                SELECT inhalt
                FROM nachrichten
                WHERE unterhaltung_id = ?
                """,
                String.class,
                unterhaltungId
        );

        Long absenderId = jdbcTemplate.queryForObject("""
                SELECT absender_id
                FROM nachrichten
                WHERE unterhaltung_id = ?
                """,
                Long.class,
                unterhaltungId
        );

        Boolean gelesen = jdbcTemplate.queryForObject("""
                SELECT gelesen
                FROM nachrichten
                WHERE unterhaltung_id = ?
                """,
                Boolean.class,
                unterhaltungId
        );

        assertEquals(ERSTE_NACHRICHT, inhalt);
        assertEquals(interessentId, absenderId);
        assertEquals(Boolean.FALSE, gelesen);
        assertEquals(
                Boolean.TRUE,
                jdbcTemplate.queryForObject("""
                SELECT u.aktualisiert_am >= n.gesendet_am
                FROM unterhaltungen u
                JOIN nachrichten n
                  ON n.unterhaltung_id = u.id
                WHERE u.id = ?
                """,
                        Boolean.class,
                        unterhaltungId
                )
        );
    }

    @Test
    void bestehendeUnterhaltungErhaelt200() throws Exception {

        starten(interessentId, anzeigeId)
                .andExpect(status().isCreated());

        Long unterhaltungId = unterhaltungId(interessentId);

        LocalDateTime erstelltAm = jdbcTemplate.queryForObject("""
                SELECT erstellt_am
                FROM unterhaltungen
                WHERE id = ?
                """,
                LocalDateTime.class,
                unterhaltungId
        );

        starten(interessentId, anzeigeId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$.anzeigeId")
                        .value(anzeigeId));

        assertEquals(1L, anzahlUnterhaltungen());

        LocalDateTime erstelltAmNachher =
                jdbcTemplate.queryForObject("""
                        SELECT erstellt_am
                        FROM unterhaltungen
                        WHERE id = ?
                        """,
                        LocalDateTime.class,
                        unterhaltungId
                );

        assertEquals(erstelltAm, erstelltAmNachher);
        assertEquals(1L, anzahlNachrichten());
    }

    @Test
    void mehrereInteressentenSindErlaubt() throws Exception {

        starten(interessentId, anzeigeId)
                .andExpect(status().isCreated());

        starten(weitererInteressentId, anzeigeId)
                .andExpect(status().isCreated());

        assertEquals(2L, anzahlUnterhaltungen());
        assertEquals(2L, anzahlNachrichten());

        assertNotEquals(
                unterhaltungId(interessentId),
                unterhaltungId(weitererInteressentId)
        );
    }

    @Test
    void eigeneAnzeigeUnterhaltenErhaelt409() throws Exception {

        starten(eigentuemerId, anzeigeId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());

    }

    @ParameterizedTest
    @CsvSource({
            "CLOSED, false",
            "CLOSED, true",
            "DELETED, false",
            "DELETED, true"
    })
    void nichtVerfuegbareAnzeigeErhaelt409(
            String zustand,
            boolean unterhaltungVorhanden
    ) throws Exception {

        if (unterhaltungVorhanden) {

            starten(interessentId, anzeigeId)
                    .andExpect(status().isCreated());
        }

        if ("CLOSED".equals(zustand)) {

            anzeigeService.anzeigeSchliessen(
                    anzeigeId,
                    eigentuemerId
            );

        } else {

            anzeigeService.anzeigeLoeschen(
                    anzeigeId,
                    eigentuemerId
            );
        }

        starten(interessentId, anzeigeId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("ADVERTISEMENT_CLOSED"));

        assertEquals(
                unterhaltungVorhanden ? 1L : 0L,
                anzahlUnterhaltungen()
        );

        assertEquals(
                unterhaltungVorhanden ? 1L : 0L,
                anzahlNachrichten()
        );
    }

    @Test
    void unbekannteAnzeigeErhaelt404() throws Exception {

        starten(interessentId, Long.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    // Gäste dürfen trotz gültigem CSRF-Token keine Unterhaltung starten.
    @Test
    void gastErhaelt401() throws Exception {

        starten(null, anzeigeId)
                .andExpect(status().isUnauthorized());

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    @Test
    void unbekannterBenutzerErhaelt401() throws Exception {

        starten(Long.MAX_VALUE, anzeigeId)
                .andExpect(status().isUnauthorized());

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    @Test
    void fehlenderCsrfTokenErhaelt403() throws Exception {

        mvc.perform(
                        post(
                                "/api/anzeigen/{id}/unterhaltungen",
                                anzeigeId
                        )
                                .with(authentication(
                                        anmeldung(interessentId)
                                ))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"inhalt": "Hallo!"}
                                        """)
                )
                .andExpect(status().isForbidden());

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    @Test
    void paralleleAnfragenErzeugenNurEineUnterhaltung()
            throws Exception {

        var executor = Executors.newFixedThreadPool(2);
        var barrier = new CyclicBarrier(2);

        try {

            var ersterAufruf = executor.submit(() -> {

                barrier.await(10, TimeUnit.SECONDS); // Synchronisiert den Start beider Threads.

                return unterhaltungService.unterhaltungStarten(
                        anzeigeId,
                        interessentId,
                        new NachrichtEingabeRequest(ERSTE_NACHRICHT)
                );
            });

            var zweiterAufruf = executor.submit(() -> {

                barrier.await(10, TimeUnit.SECONDS);

                return unterhaltungService.unterhaltungStarten(
                        anzeigeId,
                        interessentId,
                        new NachrichtEingabeRequest(ERSTE_NACHRICHT)
                );
            });

            var erstesErgebnis =
                    ersterAufruf.get(10, TimeUnit.SECONDS);

            var zweitesErgebnis =
                    zweiterAufruf.get(10, TimeUnit.SECONDS);

            assertEquals(
                    erstesErgebnis.response().id(),
                    zweitesErgebnis.response().id()
            );

            assertNotEquals(
                    erstesErgebnis.neuErstellt(),
                    zweitesErgebnis.neuErstellt()
            );

            assertEquals(1L, anzahlUnterhaltungen());
            assertEquals(1L, anzahlNachrichten());

        } finally {

            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }

    }

    /**
     * Prüft die Eindeutigkeit auch unabhängig vom Service.
     */
    @Test
    void uniqueConstraintVerhindertDuplikate()
            throws Exception {

        starten(interessentId, anzeigeId)
                .andExpect(status().isCreated());

        var fehler = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("""
                        INSERT INTO unterhaltungen (
                            anzeige_id,
                            eigentuemer_id,
                            interessent_id,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, CURRENT_TIMESTAMP,
                                CURRENT_TIMESTAMP)
                        """,
                        anzeigeId,
                        eigentuemerId,
                        interessentId
                )
        );

        SQLException ursache = assertInstanceOf(
                SQLException.class,
                NestedExceptionUtils.getMostSpecificCause(fehler)
        );

        assertEquals("23505", ursache.getSQLState());

        assertEquals(1L, anzahlUnterhaltungen());
        assertEquals(1L, anzahlNachrichten());
    }

    /**
     * Leere oder fehlende Nachrichten dürfen keine Unterhaltung erzeugen.
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "{}",
            "{\"inhalt\":null}",
            "{\"inhalt\":\"\"}",
            "{\"inhalt\":\"   \"}"
    })
    void fehlendeNachrichtErhaelt400(String json) throws Exception {

        starten(interessentId, anzeigeId, json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    /**
     * Nachrichten mit mehr als 2000 Zeichen werden abgelehnt.
     */
    @Test
    void zuLangeNachrichtErhaelt400() throws Exception {

        String json = """
                {
                    "inhalt": "%s"
                }
                """.formatted("a".repeat(2001));

        starten(interessentId, anzeigeId, json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.inhalt").exists());

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    /**
     * Erneute Startanfragen dürfen keine weitere Nachricht senden.
     */
    @Test
    void erneuterStartSendetKeineWeitereNachricht() throws Exception {

        starten(interessentId, anzeigeId)
                .andExpect(status().isCreated());

        Long unterhaltungId = unterhaltungId(interessentId);

        starten(interessentId, anzeigeId, """
                {
                    "inhalt": "Eine andere Nachricht."
                }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(unterhaltungId));

        assertEquals(1L, anzahlUnterhaltungen());
        assertEquals(1L, anzahlNachrichten());

        String inhalt = jdbcTemplate.queryForObject("""
                SELECT inhalt
                FROM nachrichten
                WHERE unterhaltung_id = ?
                """,
                String.class,
                unterhaltungId
        );

        assertEquals(ERSTE_NACHRICHT, inhalt);
    }

    /**
     * Ein Fehler beim Speichern der ersten Nachricht muss auch
     * die Erstellung der Unterhaltung zurückrollen.
     */
    @Test
    void fehlgeschlageneNachrichtFuehrtZuRollback() {

        doThrow(new DataIntegrityViolationException(
                "Simulierter Fehler beim Speichern der Nachricht."
        ))
                .when(nachrichtRepository)
                .saveAndFlush(any(Nachricht.class));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> unterhaltungService.unterhaltungStarten(
                        anzeigeId,
                        interessentId,
                        new NachrichtEingabeRequest(ERSTE_NACHRICHT)
                )
        );

        assertEquals(0L, anzahlUnterhaltungen());
        assertEquals(0L, anzahlNachrichten());
    }

    /**
     * Die erste Nachricht muss unmittelbar nach dem Start
     * in beiden Postfächern sichtbar sein.
     */
    @Test
    void neueUnterhaltungErscheintImPostfach() throws Exception {

        starten(interessentId, anzeigeId)
                .andExpect(status().isCreated());

        Long unterhaltungId = unterhaltungId(interessentId);

        mvc.perform(
                get("/api/unterhaltungen")
                        .with(authentication(anmeldung(eigentuemerId)))
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(unterhaltungId))
                .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                        .value(ERSTE_NACHRICHT))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten").value(1));

        mvc.perform(
                get("/api/unterhaltungen")
                        .with(authentication(anmeldung(interessentId)))
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(unterhaltungId))
                .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                        .value(ERSTE_NACHRICHT))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten").value(0));
    }

    // ---------------- Hilfsmethoden ----------------
    private Long unterhaltungId(Long interessentId) {

        return jdbcTemplate.queryForObject("""
                SELECT id
                FROM unterhaltungen
                WHERE anzeige_id = ?
                  AND interessent_id = ?
                """,
                Long.class,
                anzeigeId,
                interessentId
        );
    }


    private long anzahlNachrichten() {

        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM nachrichten n
                JOIN unterhaltungen u
                  ON u.id = n.unterhaltung_id
                WHERE u.anzeige_id = ?
                """,
                Long.class,
                anzeigeId
        );
    }

    private Benutzer neuerBenutzer() {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "chat-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "ChatTester"
                )
        );
    }

    private UsernamePasswordAuthenticationToken anmeldung(Long id) {

        return UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(id),
                null,
                List.of()
        );
    }

    private long anzahlUnterhaltungen() {

        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM unterhaltungen
                WHERE anzeige_id = ?
                """,
                Long.class,
                anzeigeId
        );
    }

    private ResultActions starten(
            Long benutzerId,
            Long id
    ) throws Exception {

        return starten(
                benutzerId,
                id,
                """
                {
                    "inhalt": "%s"
                }
                """.formatted(ERSTE_NACHRICHT)
        );
    }

    /**
     * Sendet eine Startanfrage mit einem frei definierbaren Request-Body.
     */
    private ResultActions starten(
            Long benutzerId,
            Long id,
            String json
    ) throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        var anfrage = post(
                "/api/anzeigen/{id}/unterhaltungen",
                id
        )
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);

        if (benutzerId != null) {

            anfrage.with(authentication(
                    anmeldung(benutzerId)
            ));
        }

        return mvc.perform(anfrage);
    }

    @AfterEach
    void aufraeumen() {

        TransactionTemplate transaktion =
                new TransactionTemplate(transactionManager);

        transaktion.executeWithoutResult(status -> {

            if (anzeigeId != null) {

                jdbcTemplate.update("""
                        DELETE FROM nachrichten
                        WHERE unterhaltung_id IN (
                            SELECT id
                            FROM unterhaltungen
                            WHERE anzeige_id = ?
                        )
                        """, anzeigeId);

                jdbcTemplate.update(
                        "DELETE FROM unterhaltungen WHERE anzeige_id = ?",
                        anzeigeId
                );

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
            }

            for (Long id : new Long[]{
                    eigentuemerId,
                    interessentId,
                    weitererInteressentId
            }) {

                if (id != null) {

                    jdbcTemplate.update(
                            "DELETE FROM benutzer WHERE id = ?",
                            id
                    );
                }
            }
        });

    }
}
