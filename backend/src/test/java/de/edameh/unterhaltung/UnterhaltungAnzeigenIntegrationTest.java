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
import de.edameh.nachricht.repository.NachrichtRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import de.edameh.unterhaltung.domain.Unterhaltung;
import de.edameh.unterhaltung.repository.UnterhaltungRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
public class UnterhaltungAnzeigenIntegrationTest extends AbstractPostgresIntegrationTest {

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
    private NachrichtRepository nachrichtRepository;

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

    @BeforeEach
    void Vorbreitung() {

        TransactionTemplate transaction
                = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(start -> {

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

            unterhaltungId = erstelleUnterhaltung(
                    anzeige,
                    leon
            );

            weitereUnterhaltungId = erstelleUnterhaltung(
                    anzeige,
                    david
            );
        });

    }

    @Test
    void abrufVeraendertKeineDaten()
            throws Exception {

        LocalDateTime aktualisiertAm =
                aktualisierungszeitpunkt();

        assertEquals(1L, anzahlUngelesenerNachrichten());

        oeffnen(unterhaltungId, eigentuemerId)
                .andExpect(status().isOk());

        oeffnen(unterhaltungId, interessentId)
                .andExpect(status().isOk());

        assertEquals(1L, anzahlUngelesenerNachrichten());

        assertEquals(
                aktualisiertAm,
                aktualisierungszeitpunkt()
        );

        assertEquals(
                1L,
                nachrichtRepository
                        .countByUnterhaltung_Id(unterhaltungId)
        );
    }


    @Test
    void gastErhaelt401() throws Exception {

        mvc.perform(
                        get("/api/unterhaltungen/{id}", unterhaltungId)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    @Test
    void unbekannterBenutzerErhaelt401() throws Exception {

        oeffnen(unterhaltungId, Long.MAX_VALUE)

                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void teilnehmerErhaelt200(
            boolean alsEigentuemer
    ) throws Exception {

        Long benutzerId = alsEigentuemer
                ? eigentuemerId
                : interessentId;

        oeffnen(unterhaltungId, benutzerId)

                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void teilnehmerAndererUnterhaltungErhaelt403()
            throws Exception {

        oeffnen(weitereUnterhaltungId, weitererInteressentId)
                .andExpect(status().isOk());


        oeffnen(unterhaltungId, weitererInteressentId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("FORBIDDEN"))

                .andExpect(jsonPath("$.nachrichten")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.eigentuemer")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.interessent")
                        .doesNotHaveJsonPath());
    }

    @Test
    void benutzerIdAusRequestWirdIgnoriert()
            throws Exception {

        mvc.perform(
                        get(
                                "/api/unterhaltungen/{id}",
                                unterhaltungId
                        )
                                .with(authentication(
                                        anmeldung(weitererInteressentId)
                                ))
                                .param(
                                        "benutzerId",
                                        interessentId.toString()
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("FORBIDDEN"));
    }

    @Test
    void unbekannteUnterhaltungErhaelt404()
            throws Exception {

        oeffnen(Long.MAX_VALUE, interessentId)

                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLOSED", "DELETED"})
    void unterhaltungBleibtBeiInaktiverAnzeigeZugaenglich(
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


        for (Long benutzerId : List.of(
                eigentuemerId,
                interessentId
        )) {

            oeffnen(unterhaltungId, benutzerId)

                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }

        oeffnen(
                unterhaltungId,
                weitererInteressentId
        )
                .andExpect(status().isForbidden());
    }


//-------------------------------------------------Hilfsmethoden--------------------------------------------------------

    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "access-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
                )
        );
    }

    private Long erstelleUnterhaltung(
            Anzeige anzeige,
            Benutzer interessent
    ) {

        Unterhaltung unterhaltung =
                unterhaltungRepository.saveAndFlush(
                        new Unterhaltung(
                                anzeige,
                                interessent
                        )
                );

        nachrichtRepository.saveAndFlush(
                new Nachricht(
                        unterhaltung,
                        interessent,
                        "Hallo, ich interessiere mich für dein Projekt."
                )
        );

        return unterhaltung.getId();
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

    private ResultActions oeffnen(
            Long UnterhaltungId,
            Long benutzerId
    ) throws Exception {

        return mvc.perform(
                get("/api/unterhaltungen/{id}", UnterhaltungId)
                        .with(authentication(
                                anmeldung(benutzerId)
                        ))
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
