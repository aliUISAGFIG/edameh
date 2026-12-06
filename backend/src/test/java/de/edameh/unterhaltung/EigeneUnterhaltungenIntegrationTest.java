package de.edameh.unterhaltung;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.repository.TechnologieRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class EigeneUnterhaltungenIntegrationTest extends AbstractPostgresIntegrationTest {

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

    private static final LocalDateTime BASIS =
            LocalDateTime.of(2026, 1, 1, 12, 0);

    private Benutzer max;
    private Benutzer leon;
    private Benutzer david;

    private Long anzeigeMaxId;
    private Long anzeigeLeonId;

    @BeforeEach
    void vorbreiten() {

        max = neuerBenutzer("Max");
        leon = neuerBenutzer("Leon");
        david = neuerBenutzer("David");

        anzeigeMaxId = neueAnzeige(max, "Java Backend Projekt").getId();

        anzeigeLeonId = neueAnzeige(leon, "Spring Boot Lernprojekt").getId();


    }

    @Test
    void gastErhaelt401() throws Exception {

        mvc.perform(get("/api/unterhaltungen"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    @Test
    void keineUnterhaltungenErgebenLeereListe()
            throws Exception {

        erstelleUnterhaltung(
                anzeigeLeonId,
                leon.getId(),
                david.getId(),
                BASIS
        );

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(anmeldung(max.getId())))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void nurEigeneUnterhaltungenWerdenGeladen()
            throws Exception {

        Long ersteUnterhaltung = erstelleUnterhaltung(
                anzeigeMaxId,
                max.getId(),
                leon.getId(),
                BASIS
        );

        Long zweiteUnterhaltung = erstelleUnterhaltung(
                anzeigeLeonId,
                leon.getId(),
                max.getId(),
                BASIS.plusHours(1)
        );

        // Unterhaltung gehört nicht zu Max.
        erstelleUnterhaltung(
                anzeigeLeonId,
                leon.getId(),
                david.getId(),
                BASIS.plusHours(2)
        );

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(max.getId())
                                ))
                                .param(
                                        "benutzerId",
                                        david.getId().toString()
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))

                .andExpect(jsonPath("$[0].id")
                        .value(zweiteUnterhaltung))

                .andExpect(jsonPath("$[0].anzeige.id")
                        .value(anzeigeLeonId))

                .andExpect(jsonPath("$[0].anzeige.titel")
                        .value("Spring Boot Lernprojekt"))

                .andExpect(jsonPath("$[0].anderePerson.id")
                        .value(leon.getId()))

                .andExpect(jsonPath("$[0].anderePerson.anzeigename")
                        .value("Leon"))

                .andExpect(jsonPath("$[1].id")
                        .value(ersteUnterhaltung))

                .andExpect(jsonPath("$[1].anzeige.id")
                        .value(anzeigeMaxId))

                .andExpect(jsonPath("$[1].anderePerson.id")
                        .value(leon.getId()))

                // Private Benutzerdaten dürfen nicht ausgegeben werden.
                .andExpect(jsonPath("$[0].anderePerson.eMail")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$[0].anderePerson.passwortHash")
                        .doesNotHaveJsonPath());
    }

    //Eine neu erstellte Unterhaltung enthält bereits ihre erste Nachricht in der Übersicht.
    @Test
    void ersteNachrichtIstSichtbar() throws Exception {

        Long unterhaltungId = erstelleUnterhaltung(
                anzeigeMaxId,
                max.getId(),
                leon.getId(),
                BASIS
        );

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(max.getId())
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id")
                        .value(unterhaltungId))
                .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                        .value("Erste Nachricht"))
                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(0));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ungeleseneNachrichtenWerdenKorrektGezaehlt(
            boolean alsEigentuemer
    ) throws Exception {

        Long unterhaltungId = erstelleUnterhaltung(
                anzeigeMaxId,
                max.getId(),
                leon.getId(),
                BASIS
        );

        erstelleNachricht(
                unterhaltungId,
                max.getId(),
                "Hallo Leon",
                BASIS.plusMinutes(1),
                false
        );

        erstelleNachricht(
                unterhaltungId,
                leon.getId(),
                "Gelesene Antwort",
                BASIS.plusMinutes(2),
                true
        );

        erstelleNachricht(
                unterhaltungId,
                leon.getId(),
                "Erste ungelesene Antwort",
                BASIS.plusMinutes(3),
                false
        );

        erstelleNachricht(
                unterhaltungId,
                leon.getId(),
                "Zweite ungelesene Antwort",
                BASIS.plusMinutes(4),
                false
        );

        erstelleNachricht(
                unterhaltungId,
                max.getId(),
                "Letzte Nachricht",
                BASIS.plusMinutes(5),
                true
        );

        Long benutzerId = alsEigentuemer
                ? max.getId()
                : leon.getId();

        Long anderePersonId = alsEigentuemer
                ? leon.getId()
                : max.getId();

        int erwarteteAnzahl = alsEigentuemer ? 2 : 1;

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(benutzerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))

                .andExpect(jsonPath("$[0].anderePerson.id")
                        .value(anderePersonId))

                .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                        .value("Letzte Nachricht"))

                .andExpect(jsonPath("$[0].letzteNachricht.gesendetAm")
                        .value("2026-01-01T12:05:00"))

                .andExpect(jsonPath("$[0].ungeleseneNachrichten")
                        .value(erwarteteAnzahl));

        // Der GET-Endpunkt darf den Lesestatus nicht verändern.
        Long ungelesen = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM nachrichten
                WHERE unterhaltung_id = ?
                  AND gelesen = false
                """,
                Long.class,
                unterhaltungId
        );

        assert ungelesen != null;
        assertEquals(3L, ungelesen.longValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLOSED", "DELETED"})
    void unterhaltungBleibtBeiInaktiverAnzeigeSichtbar(
            String zustand
    ) throws Exception {

        Long unterhaltungId = erstelleUnterhaltung(
                anzeigeMaxId,
                max.getId(),
                leon.getId(),
                BASIS
        );

        erstelleNachricht(
                unterhaltungId,
                leon.getId(),
                "Vorhandene Nachricht",
                BASIS.plusMinutes(1),
                false
        );

        if ("CLOSED".equals(zustand)) {

            jdbcTemplate.update("""
                    UPDATE anzeigen
                    SET status = 'CLOSED',
                        geschlossen_am = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """, anzeigeMaxId);

        } else {

            jdbcTemplate.update("""
                    UPDATE anzeigen
                    SET geloescht_am = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """, anzeigeMaxId);
        }

        for (Long benutzerId : List.of(max.getId(), leon.getId())) {

            mvc.perform(
                            get("/api/unterhaltungen")
                                    .with(authentication(
                                            anmeldung(benutzerId)
                                    ))
                    )
                    .andExpect(status().isOk())

                    .andExpect(jsonPath("$.length()").value(1))

                    .andExpect(jsonPath("$[0].id")
                            .value(unterhaltungId))

                    .andExpect(jsonPath("$[0].anzeige.titel")
                            .value("Java Backend Projekt"))

                    .andExpect(jsonPath("$[0].letzteNachricht.inhalt")
                            .value("Vorhandene Nachricht"));
        }
    }


    @Test
    void unterhaltungenWerdenStabilSortiert()
            throws Exception {

        Long ersteUnterhaltung = erstelleUnterhaltung(
                anzeigeMaxId,
                max.getId(),
                leon.getId(),
                BASIS
        );

        Long zweiteUnterhaltung = erstelleUnterhaltung(
                anzeigeMaxId,
                max.getId(),
                david.getId(),
                BASIS.plusHours(1)
        );

        Long dritteUnterhaltung = erstelleUnterhaltung(
                anzeigeLeonId,
                leon.getId(),
                max.getId(),
                BASIS.plusHours(5)
        );

        Long weitereAnzeigeId = neueAnzeige(
                max,
                "PostgreSQL Lernprojekt"
        ).getId();

        Long vierteUnterhaltung = erstelleUnterhaltung(
                weitereAnzeigeId,
                max.getId(),
                leon.getId(),
                BASIS.plusHours(2)
        );

        LocalDateTime nachrichtenZeit = BASIS.plusHours(4);

        erstelleNachricht(
                ersteUnterhaltung,
                leon.getId(),
                "Erste Nachricht",
                nachrichtenZeit,
                false
        );

        // Bei identischem Zeitstempel entscheidet die höhere ID.
        erstelleNachricht(
                ersteUnterhaltung,
                leon.getId(),
                "Neueste Nachricht bei gleicher Zeit",
                nachrichtenZeit,
                false
        );

        erstelleNachricht(
                zweiteUnterhaltung,
                david.getId(),
                "Nachricht von David",
                nachrichtenZeit,
                false
        );

        mvc.perform(
                        get("/api/unterhaltungen")
                                .with(authentication(
                                        anmeldung(max.getId())
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))

                .andExpect(jsonPath("$[0].id")
                        .value(dritteUnterhaltung))

                .andExpect(jsonPath("$[1].id")
                        .value(zweiteUnterhaltung))

                .andExpect(jsonPath("$[2].id")
                        .value(ersteUnterhaltung))

                .andExpect(jsonPath("$[2].letzteNachricht.inhalt")
                        .value("Neueste Nachricht bei gleicher Zeit"))

                .andExpect(jsonPath("$[3].id")
                        .value(vierteUnterhaltung));
    }


    //----------------------------------------Hilfsmethoden----------------------------------------------------------
    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "inbox-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
                )
        );
    }

    private Anzeige neueAnzeige(
            Benutzer eigentuemer,
            String titel
    ) {

        var kategorie = kategorieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        var technologie = technologieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        return anzeigeRepository.saveAndFlush(
                new Anzeige(
                        eigentuemer,
                        kategorie,
                        titel,
                        "Ich suche Unterstützung für mein Java-Projekt.",
                        Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                        Projektstand.IN_ENTWICKLUNG,
                        Set.of(Arbeitsweise.REMOTE),
                        Set.of(technologie)
                )
        );
    }

    private Long erstelleUnterhaltung(
            Long anzeigeId,
            Long eigentuemerId,
            Long interessentId,
            LocalDateTime erstelltAm
    ) {

        Long unterhaltungId = jdbcTemplate.queryForObject("""
                        INSERT INTO unterhaltungen (
                            anzeige_id,
                            eigentuemer_id,
                            interessent_id,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, ?, ?)
                        RETURNING id
                        """,
                Long.class,
                anzeigeId,
                eigentuemerId,
                interessentId,
                erstelltAm,
                erstelltAm
        );


        erstelleNachricht(
                unterhaltungId,
                interessentId,
                "Erste Nachricht",
                erstelltAm,
                true
        );

        return unterhaltungId;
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

    private UsernamePasswordAuthenticationToken anmeldung(Long id) {

        return UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(id),
                null,
                List.of()
        );
    }
}
