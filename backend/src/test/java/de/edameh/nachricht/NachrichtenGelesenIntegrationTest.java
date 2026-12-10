package de.edameh.nachricht;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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
public class NachrichtenGelesenIntegrationTest extends AbstractPostgresIntegrationTest {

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

    @Autowired
    private UnterhaltungRepository unterhaltungRepository;

    @Autowired
    private AnzeigeService anzeigeService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private static final LocalDateTime BASIS =
            LocalDateTime.of(2026, 1, 1, 12, 0);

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

            unterhaltungId = unterhaltungRepository
                    .saveAndFlush(new Unterhaltung(anzeige, leon))
                    .getId();

            weitereUnterhaltungId = unterhaltungRepository
                    .saveAndFlush(new Unterhaltung(anzeige, david))
                    .getId();

            erstelleNachricht(
                    unterhaltungId,
                    interessentId,
                    "Hallo Max",
                    BASIS,
                    false
            );

            erstelleNachricht(
                    unterhaltungId,
                    eigentuemerId,
                    "Hallo Leon",
                    BASIS.plusMinutes(1),
                    false
            );

            erstelleNachricht(
                    unterhaltungId,
                    interessentId,
                    "Ich interessiere mich für das Projekt.",
                    BASIS.plusMinutes(2),
                    false
            );

            erstelleNachricht(
                    unterhaltungId,
                    eigentuemerId,
                    "Das freut mich!",
                    BASIS.plusMinutes(3),
                    true
            );

            erstelleNachricht(
                    weitereUnterhaltungId,
                    weitererInteressentId,
                    "Nachricht einer anderen Unterhaltung.",
                    BASIS.minusMinutes(1),
                    false
            );

            setzeZeitpunkte(
                    unterhaltungId,
                    BASIS,
                    BASIS.plusMinutes(3)
            );

            setzeZeitpunkte(
                    weitereUnterhaltungId,
                    BASIS.minusMinutes(1),
                    BASIS.minusMinutes(1)
            );
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void teilnehmerMarkiertNurEmpfangeneNachrichten(
            boolean alsEigentuemer
    ) throws Exception {

        Long benutzerId = alsEigentuemer
                ? eigentuemerId
                : interessentId;

        Long andererTeilnehmerId = alsEigentuemer
                ? interessentId
                : eigentuemerId;

        markieren(unterhaltungId, benutzerId)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        List<Boolean> erwarteterLesestatus = alsEigentuemer
                ? List.of(true, false, true, true)
                : List.of(false, true, false, true);

        pruefeZustand(erwarteterLesestatus);

        // in eigenen Postfach sind keine Nachrichten mehr ungelesen.
        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(anmeldung(benutzerId)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(0));

        // Das Postfach des anderen Teilnehmers bleibt korrekt.
        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(andererTeilnehmerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(alsEigentuemer ? 1 : 2));

        // Der Absender sieht den aktualisierten Lesestatus.
        mvc.perform(
                        get(
                                "/api/unterhaltungen/{id}/nachrichten",
                                unterhaltungId
                        )
                                .with(authentication(
                                        anmeldung(andererTeilnehmerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].gelesen")
                        .value(alsEigentuemer))
                .andExpect(jsonPath("$.content[1].gelesen")
                        .value(!alsEigentuemer));
    }

    @Test
    void erneuteAnfrageErhaeltWeiterhin204()
            throws Exception {

        markieren(unterhaltungId, eigentuemerId)
                .andExpect(status().isNoContent());

        pruefeZustand(
                List.of(true, false, true, true)
        );

        markieren(unterhaltungId, eigentuemerId)
                .andExpect(status().isNoContent());

        pruefeZustand(
                List.of(true, false, true, true)
        );
    }

    @Test
    void gastErhaelt401() throws Exception {

        markieren(unterhaltungId, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));

        pruefeUnveraendertenZustand();
    }

    @Test
    void unbekannterBenutzerErhaelt401()
            throws Exception {

        markieren(unterhaltungId, Long.MAX_VALUE)
                .andExpect(status().isUnauthorized());

        pruefeUnveraendertenZustand();
    }

    @Test
    void fremderBenutzerErhaelt403() throws Exception {

        markieren(
                unterhaltungId,
                weitererInteressentId
        )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("FORBIDDEN"));

        pruefeUnveraendertenZustand();
    }

    @Test
    void unbekannteUnterhaltungErhaelt404()
            throws Exception {

        markieren(Long.MAX_VALUE, interessentId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));

        pruefeUnveraendertenZustand();
    }


    @Test
    void fehlenderCsrfTokenErhaelt403()
            throws Exception {

        mvc.perform(
                        patch(
                                "/api/unterhaltungen/{id}/gelesen",
                                unterhaltungId
                        )
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isForbidden());

        pruefeUnveraendertenZustand();
    }


    @Test
    void ungultigecsrftokenerhealt403() throws Exception {

        Cookie cookie = csrfCookie();

        mvc.perform(patch("/api/unterhaltungen/{id}/gelesen", unterhaltungId)
                .with(authentication(anmeldung(eigentuemerId)))
                .cookie(cookie)
                .header("X-XSRF-TOKEN", "ungueltig")
        ).andExpect(status().isForbidden());

        pruefeUnveraendertenZustand();

    }

    @Test
    void benutzerIdsAusRequestWerdenIgnoriert()
            throws Exception {

        mvc.perform(
                        markiereAnfrage(
                                unterhaltungId,
                                eigentuemerId
                        )
                                .param(
                                        "benutzerId",
                                        interessentId.toString()
                                )
                                .param(
                                        "andererTeilnehmerId",
                                        eigentuemerId.toString()
                                )
                )
                .andExpect(status().isNoContent());

        pruefeZustand(
                List.of(true, false, true, true)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLOSED", "DELETED"})
    void lesestatusBeiInaktiverAnzeigeAktualisierbar(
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

        markieren(unterhaltungId, eigentuemerId)
                .andExpect(status().isNoContent());

        pruefeZustand(
                List.of(true, false, true, true)
        );

        markieren(unterhaltungId, interessentId)
                .andExpect(status().isNoContent());

        pruefeZustand(
                List.of(true, true, true, true)
        );

        markieren(unterhaltungId, weitererInteressentId)
                .andExpect(status().isForbidden());

        pruefeZustand(
                List.of(true, true, true, true)
        );
    }


    /**
     * Eine nach der Lesestatusaktualisierung gesendete
     * Nachricht muss zunächst ungelesen bleiben.
     */
    @Test
    void spaetereNachrichtBleibtUngelesen()
            throws Exception {

        markieren(unterhaltungId, eigentuemerId)
                .andExpect(status().isNoContent());

        pruefeZustand(
                List.of(true, false, true, true)
        );

        Cookie csrf = csrfCookie();

        mvc.perform(
                        post(
                                "/api/unterhaltungen/{id}/nachrichten",
                                unterhaltungId
                        )
                                .with(authentication(
                                        anmeldung(interessentId)
                                ))
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "inhalt": "Eine neue Nachricht"
                                        }
                                        """)
                )
                .andExpect(status().isCreated());

        assertEquals(
                List.of(true, false, true, true, false),
                gelesenStatus(unterhaltungId)
        );

        assertEquals(
                List.of(false),
                gelesenStatus(weitereUnterhaltungId)
        );

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(1));
    }


    //--------------------------------------------Hilfsmethoden--------------------------------------------------------
    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "read-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
                )
        );
    }

    private void erstelleNachricht(
            Long unterhaltungId,
            Long absenderId,
            String inhalt,
            LocalDateTime gesendetAm,
            boolean gelesen
    ) {

        jdbcTemplate.update("""
                        INSERT INTO nachrichten (
                            unterhaltung_id,
                            absender_id,
                            inhalt,
                            gesendet_am,
                            gelesen
                        )
                        VALUES (?, ?, ?, ?, ?)
                        """,
                unterhaltungId,
                absenderId,
                inhalt,
                gesendetAm,
                gelesen
        );
    }

    private void setzeZeitpunkte(
            Long id,
            LocalDateTime erstelltAm,
            LocalDateTime aktualisiertAm
    ) {

        jdbcTemplate.update("""
                        UPDATE unterhaltungen
                        SET erstellt_am = ?,
                            aktualisiert_am = ?
                        WHERE id = ?
                        """,
                erstelltAm,
                aktualisiertAm,
                id
        );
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

    private Cookie csrfCookie() throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        return csrf;
    }

    //erstellt eine patch anfrage mit ein gultige CSRF
    private MockHttpServletRequestBuilder markiereAnfrage(
            Long unterhaltungId,
            Long benutzerId
    ) throws Exception {

        Cookie csrf = csrfCookie();

        var anfrage = patch(
                "/api/unterhaltungen/{id}/gelesen",
                unterhaltungId
        )
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue());

        if (benutzerId != null) {

            anfrage.with(authentication(
                    anmeldung(benutzerId)
            ));
        }

        return anfrage;
    }

    private ResultActions markieren(
            Long unterhaltungId,
            Long benutzerId
    ) throws Exception {

        return mvc.perform(
                markiereAnfrage(unterhaltungId, benutzerId)
        );
    }

    private List<Boolean> gelesenStatus(Long unterhaltungId) {

        return jdbcTemplate.queryForList("""
                        SELECT gelesen
                        FROM nachrichten
                        WHERE unterhaltung_id = ?
                        ORDER BY id
                        """,
                Boolean.class,
                unterhaltungId
        );
    }

    private LocalDateTime aktualisierungszeitpunkt(Long id) {

        return jdbcTemplate.queryForObject("""
                        SELECT aktualisiert_am
                        FROM unterhaltungen
                        WHERE id = ?
                        """,
                LocalDateTime.class,
                id
        );
    }

    private void pruefeZustand(
            List<Boolean> erwarteterLesestatus
    ) {

        assertEquals(
                erwarteterLesestatus,
                gelesenStatus(unterhaltungId)
        );

        assertEquals(
                List.of(false),
                gelesenStatus(weitereUnterhaltungId)
        );

        assertEquals(
                BASIS.plusMinutes(3),
                aktualisierungszeitpunkt(unterhaltungId)
        );

        assertEquals(
                BASIS.minusMinutes(1),
                aktualisierungszeitpunkt(weitereUnterhaltungId)
        );
    }


    private void pruefeUnveraendertenZustand() {

        pruefeZustand(
                List.of(false, false, false, true)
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
