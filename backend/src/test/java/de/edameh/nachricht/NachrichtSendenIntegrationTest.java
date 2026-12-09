package de.edameh.nachricht;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.nachricht.dto.NachrichtEingabeRequest;
import de.edameh.nachricht.service.NachrichtService;
import de.edameh.technologie.repository.TechnologieRepository;
import de.edameh.unterhaltung.domain.Unterhaltung;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class NachrichtSendenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @MockitoSpyBean
    private UnterhaltungRepository unterhaltungRepository;

    @Autowired
    private NachrichtService nachrichtService;

    @Autowired
    private AnzeigeService anzeigeService;

    @Autowired
    private PlatformTransactionManager transactionManager;


    private static final LocalDateTime BASIS = LocalDateTime.of(2026, 1, 1, 12, 0);

    private static final String NACHRICHT = "Hallo, ich habe eine Frage zum Projekt.";

    private static final String GUELTIGES_JSON = """
            {
                "inhalt": "%s"
            }
            """.formatted(NACHRICHT);

    private Long eigentuemerId;
    private Long interessentId;
    private Long weitererInteressentId;

    private Long anzeigeId;
    private Long unterhaltungId;
    private Long weitereUnterhaltungId;


    @BeforeEach
    void vorbereiten() {

        TransactionTemplate transaktion =
                new TransactionTemplate(transactionManager);

        transaktion.executeWithoutResult(status -> {

            Benutzer max = neuerBenutzer("Max");
            Benutzer leon = neuerBenutzer("Leon");
            Benutzer david = neuerBenutzer("David");

            eigentuemerId = max.getId();
            interessentId = leon.getId();
            weitererInteressentId = david.getId();

            var kategorie = kategorieRepository
                    .findAllByOrderByNameAsc()
                    .getFirst();

            var technologie = technologieRepository
                    .findAllByOrderByNameAsc()
                    .getFirst();

            Anzeige anzeige = anzeigeRepository.saveAndFlush(
                    new Anzeige(
                            max,
                            kategorie,
                            "Java Backend Projekt",
                            "Ich suche Unterstützung für mein Java-Projekt.",
                            Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                            Projektstand.IN_ENTWICKLUNG,
                            Set.of(Arbeitsweise.REMOTE),
                            Set.of(technologie)
                    )
            );

            anzeigeId = anzeige.getId();

            unterhaltungId = erstelleUnterhaltung(anzeige, leon, BASIS);

            weitereUnterhaltungId = erstelleUnterhaltung(anzeige, david, BASIS.plusMinutes(1));
        });
    }


    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void teilnehmerKannNachrichtSenden(
            boolean alsEigentuemer
    ) throws Exception {

        Long absenderId = alsEigentuemer
                ? eigentuemerId
                : interessentId;

        senden(unterhaltungId, absenderId, """
                {
                    "inhalt": "  Hallo!  "
                }
                """)
                .andExpect(status().isCreated())
                .andExpect(content().string(""));

        assertEquals(2L, anzahlNachrichten(unterhaltungId));
        assertEquals(1L, anzahlNachrichten(weitereUnterhaltungId));

        var nachricht = letzteNachricht();

        assertEquals(absenderId, nachricht.absenderId());
        assertEquals("Hallo!", nachricht.inhalt());
        assertFalse(nachricht.gelesen());

        assertTrue(nachricht.gesendetAm().isAfter(BASIS));

        assertEquals(
                nachricht.gesendetAm(),
                aktualisierungszeitpunkt()
        );
    }

    @Test
    void gastErhaelt401() throws Exception {

        senden(unterhaltungId, null, GUELTIGES_JSON)
                .andExpect(status().isUnauthorized());

        pruefeUnveraendertenZustand();
    }

    @Test
    void unbekannterBenutzerErhaelt401() throws Exception {

        senden(
                unterhaltungId,
                Long.MAX_VALUE,
                GUELTIGES_JSON
        )
                .andExpect(status().isUnauthorized());

        pruefeUnveraendertenZustand();
    }

    @Test
    void fremderBenutzerErhaelt403() throws Exception {

        senden(
                unterhaltungId,
                weitererInteressentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("FORBIDDEN"));

        pruefeUnveraendertenZustand();
    }


    @Test
    void unbekannteUnterhaltungErhaelt404()
            throws Exception {

        senden(
                Long.MAX_VALUE,
                interessentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));

        pruefeUnveraendertenZustand();
    }

    @Test
    void fehlenderCsrfTokenErhaelt403()
            throws Exception {

        mvc.perform(
                        post(
                                "/api/unterhaltungen/{id}/nachrichten",
                                unterhaltungId
                        )
                                .with(authentication(
                                        anmeldung(interessentId)
                                ))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(GUELTIGES_JSON)
                )
                .andExpect(status().isForbidden());

        pruefeUnveraendertenZustand();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "{}",
            "{\"inhalt\":null}",
            "{\"inhalt\":\"\"}",
            "{\"inhalt\":\"   \"}",
            "{\"inhalt\":"
    })
    void ungueltigeNachrichtErhaelt400(
            String json
    ) throws Exception {

        senden(unterhaltungId, interessentId, json)

                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));

        pruefeUnveraendertenZustand();
    }

    @Test
    void zuLangeNachrichtErhaelt400()
            throws Exception {

        String json = """
                {
                    "inhalt": "%s"
                }
                """.formatted("a".repeat(2001));

        senden(unterhaltungId, interessentId, json)

                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.inhalt")
                        .exists());

        pruefeUnveraendertenZustand();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLOSED", "DELETED"})
    void nachrichtenBeiInaktiverAnzeigeSindErlaubt(
            String zustand
    ) throws Exception {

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

        senden(
                unterhaltungId,
                interessentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isCreated());

        senden(
                unterhaltungId,
                eigentuemerId,
                GUELTIGES_JSON
        )
                .andExpect(status().isCreated());

        senden(
                unterhaltungId,
                weitererInteressentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isForbidden());

        assertEquals(3L, anzahlNachrichten(unterhaltungId));
    }

    @Test
    void wiederholteAnfrageErzeugtWeitereNachricht()
            throws Exception {

        senden(
                unterhaltungId,
                interessentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isCreated());

        senden(
                unterhaltungId,
                interessentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isCreated());

        assertEquals(3L, anzahlNachrichten(unterhaltungId));
    }

    @Test
    void absenderIdAusRequestWirdIgnoriert()
            throws Exception {

        mvc.perform(
                        sendeAnfrage(
                                unterhaltungId,
                                interessentId,
                                GUELTIGES_JSON
                        ).param("absenderId", eigentuemerId.toString())
                )
                .andExpect(status().isCreated());

        assertEquals(
                interessentId,
                letzteNachricht().absenderId()
        );
    }

    @Test
    void neueNachrichtErscheintImPostfach()
            throws Exception {

        senden(
                unterhaltungId,
                interessentId,
                GUELTIGES_JSON
        )
                .andExpect(status().isCreated());

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                        .value(NACHRICHT))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(1));

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(interessentId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                        .value(NACHRICHT))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(0));
    }

    @Test
    void fehlgeschlageneAktualisierungFuehrtZuRollback() {

        doThrow(new DataIntegrityViolationException(
                "Simulierter Fehler beim Aktualisieren."
        ))
                .when(unterhaltungRepository)
                .aktualisiereLetzteAktivitaet(
                        eq(unterhaltungId),
                        any(LocalDateTime.class)
                );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> nachrichtService.nachrichtSenden(
                        unterhaltungId,
                        interessentId,
                        new NachrichtEingabeRequest(NACHRICHT)
                )
        );

        pruefeUnveraendertenZustand();
    }

    @Test
    void paralleleNachrichtenWerdenGespeichert()
            throws Exception {

        var executor = Executors.newFixedThreadPool(2);
        var barrier = new CyclicBarrier(2);

        try {

            var ersterAufruf = executor.submit(() -> {

                barrier.await(10, TimeUnit.SECONDS);

                nachrichtService.nachrichtSenden(
                        unterhaltungId,
                        eigentuemerId,
                        new NachrichtEingabeRequest(
                                "Nachricht von Max"
                        )
                );

                return null;
            });

            var zweiterAufruf = executor.submit(() -> {

                barrier.await(10, TimeUnit.SECONDS);

                nachrichtService.nachrichtSenden(
                        unterhaltungId,
                        interessentId,
                        new NachrichtEingabeRequest(
                                "Nachricht von Leon"
                        )
                );

                return null;
            });

            ersterAufruf.get(10, TimeUnit.SECONDS);
            zweiterAufruf.get(10, TimeUnit.SECONDS);

            assertEquals(
                    3L,
                    anzahlNachrichten(unterhaltungId)
            );

            LocalDateTime neuesterZeitpunkt =
                    jdbcTemplate.queryForObject("""
                                    SELECT MAX(gesendet_am)
                                    FROM nachrichten
                                    WHERE unterhaltung_id = ?
                                    """,
                            LocalDateTime.class,
                            unterhaltungId
                    );

            assertEquals(
                    neuesterZeitpunkt,
                    aktualisierungszeitpunkt()
            );

        } finally {

            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void aktivitaetszeitpunktWirdNichtZurueckgesetzt() {

        LocalDateTime neuerZeitpunkt = BASIS.plusHours(2);
        LocalDateTime aeltererZeitpunkt = BASIS.plusHours(1);

        TransactionTemplate transaktion =
                new TransactionTemplate(transactionManager);

        transaktion.executeWithoutResult(status -> {

            unterhaltungRepository.aktualisiereLetzteAktivitaet(
                    unterhaltungId,
                    neuerZeitpunkt
            );

            unterhaltungRepository.aktualisiereLetzteAktivitaet(
                    unterhaltungId,
                    aeltererZeitpunkt
            );
        });

        assertEquals(
                neuerZeitpunkt,
                aktualisierungszeitpunkt()
        );
    }


//---------------------------------------------------Hilfmethoden-------------------------------------------------------

    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "send-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
                )
        );
    }

    private Long erstelleUnterhaltung(
            Anzeige anzeige,
            Benutzer interessent,
            LocalDateTime zeitpunkt
    ) {

        Long id = unterhaltungRepository
                .saveAndFlush(new Unterhaltung(anzeige, interessent))
                .getId();

        jdbcTemplate.update("""
                        INSERT INTO nachrichten (
                            unterhaltung_id,
                            absender_id,
                            inhalt,
                            gesendet_am,
                            gelesen
                        )
                        VALUES (?, ?, ?, ?, true)
                        """,
                id,
                interessent.getId(),
                "Erste Nachricht",
                zeitpunkt
        );

        jdbcTemplate.update("""
                        UPDATE unterhaltungen
                        SET erstellt_am = ?,
                            aktualisiert_am = ?
                        WHERE id = ?
                        """,
                zeitpunkt,
                zeitpunkt,
                id
        );

        return id;
    }

    private UsernamePasswordAuthenticationToken anmeldung(
            Long benutzerId
    ) {

        return UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(benutzerId),
                null,
                List.of()
        );
    }

    private MockHttpServletRequestBuilder sendeAnfrage(
            Long id,
            Long benutzerId,
            String json
    ) throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        var anfrage = post(
                "/api/unterhaltungen/{id}/nachrichten",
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

        return anfrage;
    }

    private ResultActions senden(
            Long id,
            Long benutzerId,
            String json
    ) throws Exception {

        return mvc.perform(
                sendeAnfrage(id, benutzerId, json)
        );
    }

    private long anzahlNachrichten(Long id) {

        return jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM nachrichten
                        WHERE unterhaltung_id = ?
                        """,
                Long.class,
                id
        );
    }

    private LocalDateTime aktualisierungszeitpunkt() {

        return jdbcTemplate.queryForObject("""
                        SELECT aktualisiert_am
                        FROM unterhaltungen
                        WHERE id = ?
                        """,
                LocalDateTime.class,
                unterhaltungId
        );
    }

    private void pruefeUnveraendertenZustand() {

        assertEquals(1L, anzahlNachrichten(unterhaltungId));
        assertEquals(1L, anzahlNachrichten(weitereUnterhaltungId));
        assertEquals(BASIS, aktualisierungszeitpunkt());
    }

    private record GespeicherteNachricht(
            Long absenderId,
            String inhalt,
            LocalDateTime gesendetAm,
            boolean gelesen
    ) {
    }


    private GespeicherteNachricht letzteNachricht() {

        return jdbcTemplate.queryForObject("""
                        SELECT absender_id, inhalt, gesendet_am, gelesen
                        FROM nachrichten
                        WHERE unterhaltung_id = ?
                        ORDER BY gesendet_am DESC, id DESC
                        LIMIT 1
                        """,
                (rs, rowNum) -> new GespeicherteNachricht(
                        rs.getLong("absender_id"),
                        rs.getString("inhalt"),
                        rs.getObject(
                                "gesendet_am",
                                LocalDateTime.class
                        ),
                        rs.getBoolean("gelesen")
                ),
                unterhaltungId
        );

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
                        """,
                        anzeigeId
                );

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
