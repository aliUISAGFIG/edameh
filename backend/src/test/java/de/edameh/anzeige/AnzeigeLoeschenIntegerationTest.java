package de.edameh.anzeige;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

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
public class AnzeigeLoeschenIntegerationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private EntityManager entityManager;

    private static final LocalDateTime ALTE_ZEIT =
            LocalDateTime.of(2026, 1, 1, 10, 0);

    private Long anzeigeId;
    private Long eigentuemerId;
    private Long teilnehmerId;
    private Long fremderId;
    private Long kategorieId;
    private Long technologieId;
    private String titel;


    @BeforeEach
    void vorbreitung() {

        Benutzer eigentuemer = neuerBenutzer();

        eigentuemerId = eigentuemer.getId();
        teilnehmerId = neuerBenutzer().getId();
        fremderId = neuerBenutzer().getId();

        var kategorie = kategorieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        var technologie = technologieRepository
                .findAllByOrderByNameAsc()
                .getFirst();

        kategorieId = kategorie.getId();
        technologieId = technologie.getId();

        titel = "Loeschen Test " + UUID.randomUUID();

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

    @ParameterizedTest
    @EnumSource(Anzeigenstatus.class)
    void eigentuemerKannAnzeigeLoeschen(
            Anzeigenstatus anzeigenstatus
    ) throws Exception {

        setzeStatus(anzeigenstatus);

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
                teilnehmerId,
                "Dein Projekt klingt interessant."
        );

        loeschen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        Anzeige anzeige = ladeNeu();


        assertNotNull(anzeige.getGeloeschtAm());

        assertTrue(anzeige.getGeloeschtAm().isAfter(ALTE_ZEIT));

        assertTrue(anzeige.getAktualisiertAm().isAfter(ALTE_ZEIT));

        assertEquals(anzeigenstatus, anzeige.getStatus());
        assertEquals(titel, anzeige.getTitel());
        assertEquals(ALTE_ZEIT, anzeige.getErstelltAm());

        assertEquals(eigentuemerId,
                anzeige.getEigentuemer().getId()
        );

        assertEquals(
                kategorieId,
                anzeige.getKategorie().getId()
        );

        if (anzeigenstatus == Anzeigenstatus.CLOSED) {
            assertEquals(
                    ALTE_ZEIT,
                    anzeige.getGeschlossenAm()
            );
        } else {
            assertNull(anzeige.getGeschlossenAm());
        }


        assertEquals(
                Set.of(Arbeitsweise.REMOTE),
                anzeige.getArbeitsweisen()
        );

        assertEquals(
                List.of(technologieId),
                anzeige.getTechnologien()
                        .stream()
                        .map(Technologie::getId)
                        .toList()
        );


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


    @ParameterizedTest
    @EnumSource(Anzeigenstatus.class)
    void geloeschteAnzeigeIstNichtMehrSichtbar(
            Anzeigenstatus anzeigenstatus
    ) throws Exception {

        setzeStatus(anzeigenstatus);
        erstelleUnterhaltung();


        mvc.perform(
                        get("/api/anzeigen")
                                .param("suchbegriff", titel)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(
                        anzeigenstatus == Anzeigenstatus.ACTIVE ? 1 : 0
                ));


        mvc.perform(
                        get("/api/anzeigen/meine")
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        loeschen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();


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
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));


        detailsVon(null)
                .andExpect(status().isNotFound());

        detailsVon(eigentuemerId)
                .andExpect(status().isNotFound());

        detailsVon(teilnehmerId)
                .andExpect(status().isNotFound());

        detailsVon(fremderId)
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fremderBenutzerDarfNichtLoeschen(
            boolean istTeilnehmer
    ) throws Exception {

        if (istTeilnehmer) {
            erstelleUnterhaltung();
        }

        Long benutzerId = istTeilnehmer ? teilnehmerId : fremderId;

        loeschen(benutzerId, anzeigeId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertNull(geloeschtAmAusDb());
    }


    @Test
    void gastDarfNichtLoeschen() throws Exception {

        loeschen(null, anzeigeId)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        assertNull(geloeschtAmAusDb());
    }

    @Test
    void fehlenderCsrfTokenWirdAbgelehnt() throws Exception {

        mvc.perform(
                        delete("/api/anzeigen/{id}", anzeigeId)
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                )
                .andExpect(status().isForbidden());

        assertNull(geloeschtAmAusDb());
    }

    @Test
    void unbekannteAnzeigeLiefert404() throws Exception {

        loeschen(eigentuemerId, Long.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void erneutesLoeschenLiefert404() throws Exception {

        loeschen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent());

        Anzeige anzeige = ladeNeu();

        LocalDateTime geloeschtAm = anzeige.getGeloeschtAm();

        LocalDateTime aktualisiertAm = anzeige.getAktualisiertAm();

        assertNotNull(geloeschtAm);

        loeschen(eigentuemerId, anzeigeId)
                .andExpect(status().isNotFound());

        assertEquals(geloeschtAm, geloeschtAmAusDb());

        LocalDateTime gespeichertAm =
                jdbcTemplate.queryForObject("""
                        SELECT aktualisiert_am
                        FROM anzeigen
                        WHERE id = ?
                        """,
                        LocalDateTime.class,
                        anzeigeId
                );

        assertEquals(aktualisiertAm, gespeichertAm);
    }

    @Test
    void geloeschteAnzeigeKannNichtMehrVeraendertWerden()
            throws Exception {

        loeschen(eigentuemerId, anzeigeId)
                .andExpect(status().isNoContent());

        Anzeige anzeige = ladeNeu();

        LocalDateTime geloeschtAm = anzeige.getGeloeschtAm();

        String json = """
                {
                  "titel": "Neuer Projekttitel",
                  "beschreibung": "Ich suche Unterstützung für mein Java-Projekt.",
                  "anzeigentyp": "UNTERSTUETZUNG_GESUCHT",
                  "kategorieId": %d,
                  "projektstand": "IN_ENTWICKLUNG",
                  "arbeitsweisen": ["REMOTE"],
                  "technologieIds": [%d]
                }
                """.formatted(kategorieId, technologieId);

        Cookie csrf = csrfCookie();

        // versuch bearbeiten einer gelöchter Anzeige
        mvc.perform(
                        put("/api/anzeigen/{id}", anzeigeId)
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isNotFound());

        // versuch für schliessen einer gelöchter Anzeige
        mvc.perform(
                        post(
                                "/api/anzeigen/{id}/schliessen",
                                anzeigeId
                        )
                                .with(authentication(
                                        anmeldung(eigentuemerId)
                                ))
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                )
                .andExpect(status().isNotFound());

        assertEquals(geloeschtAm, geloeschtAmAusDb());

        String gespeicherterTitel =
                jdbcTemplate.queryForObject("""
                        SELECT titel
                        FROM anzeigen
                        WHERE id = ?
                        """,
                        String.class,
                        anzeigeId
                );

        assertEquals(titel, gespeicherterTitel);
    }


    //____________________________________________________Hilfsmethoden_______________________________________________________
    private Benutzer neuerBenutzer() {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "loeschen-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "LoeschenTester"
                )
        );
    }


    private void setzeStatus(Anzeigenstatus anzeigenstatus) {

        if (anzeigenstatus == Anzeigenstatus.CLOSED) {

            jdbcTemplate.update("""
                            UPDATE anzeigen
                            SET status = 'CLOSED',
                                geschlossen_am = ?
                            WHERE id = ?
                            """,
                    ALTE_ZEIT,
                    anzeigeId
            );

            entityManager.clear();
        }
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
                teilnehmerId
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


    private ResultActions loeschen(
            Long benutzerId,
            Long id
    ) throws Exception {

        Cookie csrf = csrfCookie();

        var anfrage = delete("/api/anzeigen/{id}", id)
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue());

        if (benutzerId != null) {
            anfrage.with(authentication(
                    anmeldung(benutzerId)
            ));
        }

        return mvc.perform(anfrage);
    }


    private ResultActions detailsVon(Long benutzerId)
            throws Exception {

        var anfrage = get("/api/anzeigen/{id}", anzeigeId);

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


    private LocalDateTime geloeschtAmAusDb() {

        return jdbcTemplate.queryForObject("""
                        SELECT geloescht_am
                        FROM anzeigen
                        WHERE id = ?
                        """,
                LocalDateTime.class,
                anzeigeId
        );
    }


}
