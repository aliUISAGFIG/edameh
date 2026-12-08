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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class NachrichtenLadenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mvc;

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


    private Long eigentuemerId;
    private Long interessentId;
    private Long weitererInteressentId;

    private Long anzeigeId;
    private Long unterhaltungId;
    private Long weitereUnterhaltungId;

    private Long ersteNachrichtId;
    private Long zweiteNachrichtId;
    private Long dritteNachrichtId;
    private Long vierteNachrichtId;
    private Long fuenfteNachrichtId;

    private static final LocalDateTime BASIS =
            LocalDateTime.of(2026, 1, 1, 12, 0);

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

            ersteNachrichtId = erstelleNachricht(
                    unterhaltungId,
                    interessentId,
                    "Hallo Max",
                    BASIS,
                    true
            );

            zweiteNachrichtId = erstelleNachricht(
                    unterhaltungId,
                    eigentuemerId,
                    "Hallo Leon",
                    BASIS.plusMinutes(1),
                    false
            );

            dritteNachrichtId = erstelleNachricht(
                    unterhaltungId,
                    interessentId,
                    "Ich interessiere mich für das Projekt.",
                    BASIS.plusMinutes(2),
                    true
            );

            vierteNachrichtId = erstelleNachricht(
                    unterhaltungId,
                    interessentId,
                    "Ich kenne bereits Spring Boot.",
                    BASIS.plusMinutes(3),
                    false
            );

            // Identischer Zeitstempel zur vorherigen Nachricht.
            fuenfteNachrichtId = erstelleNachricht(
                    unterhaltungId,
                    eigentuemerId,
                    "Das klingt sehr gut!",
                    BASIS.plusMinutes(3),
                    false
            );

            erstelleNachricht(
                    weitereUnterhaltungId,
                    weitererInteressentId,
                    "Private Nachricht einer anderen Unterhaltung.",
                    BASIS.plusHours(1),
                    false
            );
        });


    }

    @Test
    void gastErhaelt401() throws Exception {

        mvc.perform(
                        get(
                                "/api/unterhaltungen/{id}/nachrichten",
                                unterhaltungId
                        )
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    @Test
    void unbekannterBenutzerErhaelt401() throws Exception {

        laden(unterhaltungId, Long.MAX_VALUE)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fremderBenutzerErhaelt403() throws Exception {

        laden(weitereUnterhaltungId, weitererInteressentId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()")
                        .value(1));

        laden(unterhaltungId, weitererInteressentId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("FORBIDDEN"))
                .andExpect(jsonPath("$.content")
                        .doesNotHaveJsonPath());
    }

    @Test
    void nachrichtenWerdenKorrektPaginiert()
            throws Exception {

        laden(unterhaltungId, interessentId, 0, 2)

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))

                .andExpect(jsonPath("$.content[0].id")
                        .value(vierteNachrichtId))

                .andExpect(jsonPath("$.content[1].id")
                        .value(fuenfteNachrichtId))

                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        laden(unterhaltungId, interessentId, 1, 2)

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))

                .andExpect(jsonPath("$.content[0].id")
                        .value(zweiteNachrichtId))

                .andExpect(jsonPath("$.content[1].id")
                        .value(dritteNachrichtId))

                .andExpect(jsonPath("$.page").value(1));

        laden(unterhaltungId, interessentId, 2, 2)

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))

                .andExpect(jsonPath("$.content[0].id")
                        .value(ersteNachrichtId));

        // Eine Seite außerhalb des vorhandenen Bereichs ist leer.
        laden(unterhaltungId, interessentId, 3, 2)

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));


        laden(unterhaltungId, interessentId, 0, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id")
                        .value(fuenfteNachrichtId));

        laden(unterhaltungId, interessentId, 1, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id")
                        .value(vierteNachrichtId));
    }

    @Test
    void maximaleSeitengroesseIst100()
            throws Exception {

        laden(unterhaltungId, interessentId, 0, 100)

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.content.length()").value(5));
    }

    @ParameterizedTest
    @CsvSource({
            "page, -1",
            "size, 0",
            "size, 101",
            "page, abc",
            "size, abc",
            "page, 2147483648",
            "page, 2147483647"
    })
    void ungueltigePaginationErhaelt400(
            String parameter,
            String wert
    ) throws Exception {

        mvc.perform(
                        get(
                                "/api/unterhaltungen/{id}/nachrichten",
                                unterhaltungId
                        )
                                .with(authentication(
                                        anmeldung(interessentId)
                                ))
                                .param(parameter, wert)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors." + parameter)
                        .exists());
    }


    // ---------------- Hilfsmethoden ----------------
    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "messages-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
                )
        );
    }

    @Test
    void unbekannteUnterhaltungErhaelt404()
            throws Exception {

        laden(Long.MAX_VALUE, interessentId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLOSED", "DELETED"})
    void nachrichtenBleibenBeiInaktiverAnzeigeVerfuegbar(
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

        for (Long id : List.of(
                eigentuemerId,
                interessentId
        )) {

            laden(unterhaltungId, id)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()")
                            .value(5));
        }

        laden(unterhaltungId, weitererInteressentId)
                .andExpect(status().isForbidden());
    }


    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void teilnehmerErhaeltNachrichten(
            boolean alsEigentuemer
    ) throws Exception {

        Long benutzerId = alsEigentuemer
                ? eigentuemerId
                : interessentId;

        laden(unterhaltungId, benutzerId)

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.content.length()")
                        .value(5))

                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(1))

                .andExpect(jsonPath("$.content[0].id")
                        .value(ersteNachrichtId))

                .andExpect(jsonPath("$.content[0].absender.id")
                        .value(interessentId))

                .andExpect(jsonPath("$.content[0].absender.anzeigename")
                        .value("Leon"))

                .andExpect(jsonPath("$.content[0].inhalt")
                        .value("Hallo Max"))

                .andExpect(jsonPath("$.content[0].gesendetAm")
                        .value("2026-01-01T12:00:00"))

                .andExpect(jsonPath("$.content[0].gelesen")
                        .value(true))

                .andExpect(jsonPath("$.content[1].gelesen").
                        value(false))

                .andExpect(jsonPath("$.content[4].id")
                        .value(fuenfteNachrichtId))

                .andExpect(jsonPath("$.content[4].absender.id")
                        .value(eigentuemerId))

                .andExpect(jsonPath("$.content[4].gelesen")
                        .value(false))

                .andExpect(jsonPath("$.content[0].absender.eMail")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.content[0].absender.passwortHash")
                        .doesNotHaveJsonPath());
    }

    @Test
    void abrufVeraendertLesestatusNicht()
            throws Exception {

        assertEquals(3L, anzahlUngelesenerNachrichten());

        laden(unterhaltungId, eigentuemerId)
                .andExpect(status().isOk());

        laden(unterhaltungId, interessentId)
                .andExpect(status().isOk());

        assertEquals(3L, anzahlUngelesenerNachrichten());
    }

//--------------------------------------------------Hilfmethoden--------------------------------------------------------
    private Long erstelleNachricht(
            Long unterhaltungId,
            Long absenderId,
            String inhalt,
            LocalDateTime gesendetAm,
            boolean gelesen
    ) {

        return jdbcTemplate.queryForObject("""
                        INSERT INTO nachrichten (
                            unterhaltung_id,
                            absender_id,
                            inhalt,
                            gesendet_am,
                            gelesen
                        )
                        VALUES (?, ?, ?, ?, ?)
                        RETURNING id
                        """,
                Long.class,
                unterhaltungId,
                absenderId,
                inhalt,
                gesendetAm,
                gelesen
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

    private ResultActions laden(
            Long id,
            Long benutzerId,
            int page,
            int size
    ) throws Exception {

        return mvc.perform(
                get("/api/unterhaltungen/{id}/nachrichten", id)
                        .with(authentication(
                                anmeldung(benutzerId)
                        ))
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size))
        );
    }

    private ResultActions laden(
            Long id,
            Long benutzerId
    ) throws Exception {

        return mvc.perform(
                get("/api/unterhaltungen/{id}/nachrichten", id)
                        .with(authentication(
                                anmeldung(benutzerId)
                        ))
        );
    }


    private long anzahlUngelesenerNachrichten() {

        return jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM nachrichten
                        WHERE unterhaltung_id = ?
                          AND gelesen = false
                        """,
                Long.class,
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
