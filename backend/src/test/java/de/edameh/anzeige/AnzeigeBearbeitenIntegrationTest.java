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
import java.util.stream.Collectors;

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
public class AnzeigeBearbeitenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    private static final LocalDateTime ALTE_ZEIT =
            LocalDateTime.of(2026, 1, 1, 10, 0);

    private Long anzeigeId;
    private Long eigentuemerId;
    private Long fremderId;
    private Long alteKategorieId;
    private Long neueKategorieId;
    private Long alteTechnologieId;
    private Long neueTechnologieId;

    //vor jeder test wird eine Anzeige und 2 Benutzer erstellt
    @BeforeEach
    void vorbreiten() {
        Benutzer eigentuemer = neuerBenutzer();
        Benutzer fremder = neuerBenutzer();

        eigentuemerId = eigentuemer.getId();
        fremderId = fremder.getId();

        var kategorien =
                kategorieRepository.findAllByOrderByNameAsc();

        var technologien =
                technologieRepository.findAllByOrderByNameAsc();

        alteKategorieId = kategorien.get(0).getId();
        neueKategorieId = kategorien.get(1).getId();

        alteTechnologieId = technologien.get(0).getId();
        neueTechnologieId = technologien.get(1).getId();

        Anzeige anzeige = new Anzeige(
                eigentuemer,
                kategorien.getFirst(),
                "Altes Java-Projekt",
                "Ich suche Hilfe fuer ein Java-Projekt.",
                Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                Projektstand.IN_ENTWICKLUNG,
                Set.of(Arbeitsweise.REMOTE),
                Set.of(technologien.get(0)),
                "Dortmund",
                "https://example.com/alt"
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
    void eigentuemerKannAnzeigeBearbeiten() throws Exception {

        String json = daten(
                neueKategorieId,
                neueTechnologieId,
                "[\"REMOTE\", \"HYBRID\"]"
        )
                .replace("Altes Java-Projekt", "Neues React-Projekt")
                .replace(
                        "Ich suche Hilfe fuer ein Java-Projekt.",
                        "Ich suche Hilfe fuer ein neues Projekt."
                )
                .replace(
                        "UNTERSTUETZUNG_GESUCHT",
                        "PROJEKT_GESUCHT"
                )
                .replace(
                        "IN_ENTWICKLUNG",
                        "PROTOTYP_VORHANDEN"
                )
                .replace("\"Dortmund\"", "\"  Essen  \"")
                .replace("\"https://example.com/alt\"", "null");

        bearbeiten(eigentuemerId, anzeigeId, json)
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        Anzeige anzeige = ladeNeu();

        assertEquals(anzeigeId, anzeige.getId());
        assertEquals("Neues React-Projekt", anzeige.getTitel());

        assertEquals(
                "Ich suche Hilfe fuer ein neues Projekt.",
                anzeige.getBeschreibung()
        );

        assertEquals(
                neueKategorieId,
                anzeige.getKategorie().getId()
        );

        assertEquals(
                Anzeigentyp.PROJEKT_GESUCHT,
                anzeige.getAnzeigentyp()
        );

        assertEquals(
                Projektstand.PROTOTYP_VORHANDEN,
                anzeige.getProjektstand()
        );

        assertEquals(
                Set.of(Arbeitsweise.REMOTE, Arbeitsweise.HYBRID),
                anzeige.getArbeitsweisen()
        );

        assertEquals(
                Set.of(neueTechnologieId),
                technologieIds(anzeige)
        );

        assertEquals("Essen", anzeige.getStandort());
        assertNull(anzeige.getProjektlink());

        // اطلاعات غیرقابل ویرایش باید حفظ شوند.
        assertEquals(
                eigentuemerId,
                anzeige.getEigentuemer().getId()
        );

        assertEquals(Anzeigenstatus.ACTIVE, anzeige.getStatus());
        assertEquals(ALTE_ZEIT, anzeige.getErstelltAm());

        assertTrue(
                anzeige.getAktualisiertAm().isAfter(ALTE_ZEIT)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "technologien",
            "arbeitsweisen"
    })
    void nurSammlungWirdBearbeitet(String feld) throws Exception {

        String json = switch (feld) {
            case "technologien" -> daten(
                    alteKategorieId,
                    neueTechnologieId,
                    "[\"REMOTE\"]"
            );

            case "arbeitsweisen" -> daten(
                    alteKategorieId,
                    alteTechnologieId,
                    "[\"HYBRID\"]"
            );

            default -> throw new IllegalArgumentException(feld);
        };

        bearbeiten(eigentuemerId, anzeigeId, json)
                .andExpect(status().isOk());

        Anzeige anzeige = ladeNeu();

        if ("technologien".equals(feld)) {

            assertEquals(Set.of(neueTechnologieId), technologieIds(anzeige));

            assertEquals(Set.of(Arbeitsweise.REMOTE), anzeige.getArbeitsweisen());

        } else {

            assertEquals(Set.of(Arbeitsweise.HYBRID), anzeige.getArbeitsweisen());

            assertEquals(Set.of(alteTechnologieId), technologieIds(anzeige));
        }

        assertEquals("Altes Java-Projekt", anzeige.getTitel());

        assertTrue(anzeige.getAktualisiertAm().isAfter(ALTE_ZEIT));
    }

    @Test
    void geschlosseneAnzeigeBleibtGeschlossen() throws Exception {

        LocalDateTime geschlossenAm = ALTE_ZEIT.plusDays(1);

        jdbcTemplate.update(
                """
                        UPDATE anzeigen
                        SET status = 'CLOSED',
                            geschlossen_am = ?
                        WHERE id = ?
                        """, geschlossenAm, anzeigeId
        );


        entityManager.clear();

        bearbeiten(eigentuemerId, anzeigeId, geaenderteDaten());

        Anzeige anzeige = ladeNeu();

        assertEquals("Neuer Projekttitel", anzeige.getTitel());
        assertEquals(Anzeigenstatus.CLOSED, anzeige.getStatus());
        assertEquals(geschlossenAm, anzeige.getGeschlossenAm());

    }

    @Test
    void fremderBenutzerDarfNichtBearbeiten() throws Exception {

        bearbeiten(fremderId, anzeigeId, geaenderteDaten())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        titelUnveraendert();
    }

    @Test
    void UnterhaltungBentutzerDarfNichtBearbeiten() throws Exception {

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
                anzeigeId,
                eigentuemerId,
                fremderId
        );

        bearbeiten(fremderId, anzeigeId, geaenderteDaten())
                .andExpect(status().isForbidden());

        titelUnveraendert();

    }

    @Test
    void gastDarfNichtBearbeiten() throws Exception {

        bearbeiten(null, anzeigeId, geaenderteDaten())
                .andExpect(status().isUnauthorized());

        titelUnveraendert();
    }

    @Test
    void fehlendeCsrfTokenWirdAbgelehnt() throws Exception {

        mvc.perform(put("/api/anzeigen/{id}", anzeigeId)

                .with(authentication(anmeldung(eigentuemerId)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(geaenderteDaten())

                         ).andExpect(status().isForbidden());

        titelUnveraendert();


    }


    private Benutzer neuerBenutzer() {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "bearbeiten-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "BearbeitenTester"
                )
        );
    }

    //Hilfsmethode (erstellt eine Json-Anzeige)
    private String daten(
            Long kategorieId,
            Long technologieId,
            String arbeitsweisenJson
    ) {

        return """
                {
                  "titel": "Altes Java-Projekt",
                  "beschreibung": "Ich suche Hilfe fuer ein Java-Projekt.",
                  "anzeigentyp": "UNTERSTUETZUNG_GESUCHT",
                  "kategorieId": %d,
                  "projektstand": "IN_ENTWICKLUNG",
                  "arbeitsweisen": %s,
                  "standort": "Dortmund",
                  "projektlink": "https://example.com/alt",
                  "technologieIds": [%d]
                }
                """.formatted(
                kategorieId,
                arbeitsweisenJson,
                technologieId
        );
    }

    //Hilfsmethode (یک درخواست معتبر با عنوان تغییر یافته ایجاد می‌کند)
    private String geaenderteDaten() {

        return daten(alteKategorieId, alteTechnologieId, "[\"REMOTE\"]")
                .replace("Altes Java-Projekt", "Neuer Projekttitel");
    }

    //bearbeitet Anzeige {id} mit {json}
    private ResultActions bearbeiten(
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

        var anfrage = put("/api/anzeigen/{id}", id)
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);

        if (benutzerId != null) {
            anfrage.with(authentication(anmeldung(benutzerId)));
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

    private Set<Long> technologieIds(Anzeige anzeige) {

        return anzeige.getTechnologien()
                .stream()
                .map(Technologie::getId)
                .collect(Collectors.toSet());
    }

    //حافظه رو خالی میکنه و یکبار دیگه از پایگاه داده میخونه
    private Anzeige ladeNeu() {

        entityManager.flush();
        entityManager.clear();

        return anzeigeRepository.findById(anzeigeId)
                .orElseThrow();
    }


    private void titelUnveraendert() {

        String titel = jdbcTemplate.queryForObject(
                "SELECT titel FROM anzeigen WHERE id = ?",
                String.class,
                anzeigeId
        );

        assertEquals("Altes Java-Projekt", titel);
    }


}
