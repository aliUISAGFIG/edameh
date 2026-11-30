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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AnzeigeDetailsIntegrationTest extends AbstractPostgresIntegrationTest {


    @Autowired
    private MockMvc mvc;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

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


    @ParameterizedTest
    @CsvSource({
            "ACTIVE, GAST, 200",
            "ACTIVE, EIGENTUEMER, 200",
            "ACTIVE, FREMD, 200",
            "CLOSED, GAST, 401",
            "CLOSED, EIGENTUEMER, 200",
            "CLOSED, TEILNEHMER, 200",
            "CLOSED, FREMD, 403",
            "GELOESCHT, GAST, 404",
            "GELOESCHT, EIGENTUEMER, 404",
            "GELOESCHT, TEILNEHMER, 404",
            "GELOESCHT, FREMD, 404"
    })
    void detailZugriffWirdKorrektGeprueft(
            String anzeigenzustand,
            String benutzertyp,
            int erwarteterStatus
    ) throws Exception {


        Benutzer eigentuemer = neuerBenutzer();
        Benutzer teilnehmer = neuerBenutzer();
        Benutzer fremder = neuerBenutzer();

        Anzeige anzeige = neueAnzeige(eigentuemer);


        jdbcTemplate.update("""
                        INSERT INTO unterhaltungen (
                            anzeige_id,
                            eigentuemer_id,
                            interessent_id,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        """,
                anzeige.getId(),
                eigentuemer.getId(),
                teilnehmer.getId()
        );


        if (!"ACTIVE".equals(anzeigenzustand)) {
            jdbcTemplate.update("""
                            UPDATE anzeigen
                            SET status = 'CLOSED',
                                geschlossen_am = CURRENT_TIMESTAMP
                            WHERE id = ?
                            """,
                    anzeige.getId()
            );
        }

        if ("GELOESCHT".equals(anzeigenzustand)) {
            jdbcTemplate.update("""
                            UPDATE anzeigen
                            SET geloescht_am = CURRENT_TIMESTAMP
                            WHERE id = ?
                            """,
                    anzeige.getId()
            );
        }


        entityManager.clear();


        Long benutzerId = switch (benutzertyp) {
            case "EIGENTUEMER" -> eigentuemer.getId();
            case "TEILNEHMER" -> teilnehmer.getId();
            case "FREMD" -> fremder.getId();
            case "GAST" -> null;
            default -> throw new IllegalArgumentException(benutzertyp);
        };

        var anfrage = get("/api/anzeigen/{id}", anzeige.getId());


        if (benutzerId != null) {
            var anmeldung =
                    UsernamePasswordAuthenticationToken.authenticated(
                            new AngemeldeterBenutzer(benutzerId),
                            null,
                            List.of()
                    );

            anfrage.with(authentication(anmeldung));
        }


        var ergebnis = mvc.perform(anfrage)
                .andExpect(status().is(erwarteterStatus));


        if (erwarteterStatus == 200) {
            ergebnis
                    .andExpect(jsonPath("$.id").value(anzeige.getId()))
                    .andExpect(jsonPath("$.eigentuemer.id")
                            .value(eigentuemer.getId()))
                    .andExpect(jsonPath("$.beschreibung")
                            .value(anzeige.getBeschreibung()))
                    .andExpect(jsonPath("$.arbeitsweisen[0]")
                            .value("REMOTE"))
                    .andExpect(jsonPath("$.technologien.length()")
                            .value(1))
                    .andExpect(jsonPath("$.eigentuemer.eMail")
                            .doesNotExist())
                    .andExpect(jsonPath("$.eigentuemer.passwortHash")
                            .doesNotExist());
        }


    }

    @Test
    void unbekannteAnzeigeLiefert404() throws Exception {

        mvc.perform(get("/api/anzeigen/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void teilnehmerAndererAnzeigeHatKeinenZugriff()
            throws Exception {

        Benutzer eigentuemer = neuerBenutzer();
        Benutzer teilnehmer = neuerBenutzer();

        Anzeige ersteAnzeige = neueAnzeige(eigentuemer);
        Anzeige zweiteAnzeige = neueAnzeige(eigentuemer);


        jdbcTemplate.update("""
                        INSERT INTO unterhaltungen (
                            anzeige_id,
                            eigentuemer_id,
                            interessent_id,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        """,
                ersteAnzeige.getId(),
                eigentuemer.getId(),
                teilnehmer.getId()
        );


        jdbcTemplate.update("""
                        UPDATE anzeigen
                        SET status = 'CLOSED',
                            geschlossen_am = CURRENT_TIMESTAMP
                        WHERE id = ?
                        """,
                zweiteAnzeige.getId()
        );

        entityManager.clear();

        var anmeldung =
                UsernamePasswordAuthenticationToken.authenticated(
                        new AngemeldeterBenutzer(teilnehmer.getId()),
                        null,
                        List.of()
                );

        mvc.perform(
                        get("/api/anzeigen/{id}", zweiteAnzeige.getId())
                                .with(authentication(anmeldung))
                )
                .andExpect(status().isForbidden());
    }


    private Benutzer neuerBenutzer() {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "details-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "DetailsTester"
                )
        );
    }


    private Anzeige neueAnzeige(Benutzer eigentuemer) {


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
                Set.of(technologie),
                null,
                "https://example.com"
        );

        return anzeigeRepository.saveAndFlush(anzeige);
    }


}
