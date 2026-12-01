package de.edameh.profile;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.profile.domain.Profil;
import de.edameh.profile.repository.ProfilRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class EigenesProfilIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ProfilRepository profilRepository;


    @Test
    void gastErhaelt401() throws Exception {

        mvc.perform(get("/api/profile/ich"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    /**
     * Nach der Registrierung muss das leere Profil
     * über die automatisch erstellte Session erreichbar sein.
     */
    @Test
    void neuerBenutzerErhaeltLeeresProfil() throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        String email =
                "profil-" + UUID.randomUUID() + "@example.com";

        String json = """
                {
                  "eMail": "%s",
                  "anzeigename": "ProfilTester",
                  "passwort": "TestPasswort123",
                  "passwortBestaetigung": "TestPasswort123"
                }
                """.formatted(email);

        var registrierung = mvc.perform(
                        post("/api/registrierung")
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isCreated())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) registrierung
                        .getRequest()
                        .getSession(false);

        assertNotNull(session);

        mvc.perform(
                        get("/api/profile/ich")
                                .session(session)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.benutzerId").isNumber())
                .andExpect(jsonPath("$.anzeigename")
                        .value("ProfilTester"))

                .andExpect(jsonPath("$.ueberMich")
                        .value(nullValue()))
                .andExpect(jsonPath("$.standort")
                        .value(nullValue()))
                .andExpect(jsonPath("$.arbeitsweise")
                        .value(nullValue()))
                .andExpect(jsonPath("$.githubLink")
                        .value(nullValue()))
                .andExpect(jsonPath("$.linkedinLink")
                        .value(nullValue()))

                .andExpect(jsonPath("$.technologien").isArray())
                .andExpect(jsonPath("$.technologien.length()")
                        .value(0))

                .andExpect(jsonPath("$.statistik.aktiveAnzeigen")
                        .value(0))
                .andExpect(jsonPath("$.statistik.unterhaltungen")
                        .value(0))
                .andExpect(jsonPath("$.statistik.mitgliedSeit")
                        .isString())

                .andExpect(jsonPath("$.eMail")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwortHash")
                        .doesNotHaveJsonPath());
    }

    @Test
    void fehlendesProfilErhaelt404() throws Exception {

        Benutzer benutzer =
                neuerBenutzer("OhneProfilTester");

        mvc.perform(
                        get("/api/profile/ich")
                                .with(authentication(
                                        anmeldung(benutzer.getId())
                                ))
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));
    }


    @Test
    void eigenesProfilMitStatistikWirdGeladen()
            throws Exception {

        Benutzer benutzer = neuerBenutzer("ProfilTester");
        Benutzer fremder = neuerBenutzer("AndererBenutzer");
        Benutzer dritter = neuerBenutzer("DritterBenutzer");

        Profil profil = profilRepository.saveAndFlush(
                new Profil(benutzer)
        );

        profilRepository.saveAndFlush(new Profil(fremder));

        Long benutzerId = benutzer.getId();
        Long benutzerprofilId = profil.getId();

        // Speichert vorbereitete Profildaten direkt in der Datenbank.
        jdbcTemplate.update("""
                        UPDATE profile
                        SET ueber_mich = ?,
                            standort = ?,
                            arbeitsweise = ?,
                            github_link = ?,
                            linkedin_link = ?
                        WHERE id = ?
                        """,
                "Ich entwickle Java-Backend-Anwendungen.",
                "Dortmund",
                "REMOTE",
                "https://github.com/beispiel",
                "https://www.linkedin.com/in/beispiel",
                benutzerprofilId
        );

        // Das Mitgliedsdatum stammt aus der Benutzertabelle.
        jdbcTemplate.update("""
                        UPDATE benutzer
                        SET erstellt_am = ?
                        WHERE id = ?
                        """,
                LocalDateTime.of(2026, 1, 15, 10, 0),
                benutzerId
        );

        var technologien =
                technologieRepository.findAllByOrderByNameAsc();

        var ersteTechnologie = technologien.get(0);
        var zweiteTechnologie = technologien.get(1);

        // Die Technologien werden in umgekehrter Reihenfolge eingefügt.
        jdbcTemplate.update("""
                        INSERT INTO profil_technologien (
                            profil_id, technologie_id
                        )
                        VALUES (?, ?), (?, ?)
                        """,
                benutzerprofilId,
                zweiteTechnologie.getId(),
                benutzerprofilId,
                ersteTechnologie.getId()
        );

        Anzeige aktiv = neueAnzeige(benutzer);
        Anzeige geschlossen = neueAnzeige(benutzer);
        Anzeige geloescht = neueAnzeige(benutzer);
        Anzeige fremdeAnzeige = neueAnzeige(fremder);

        jdbcTemplate.update("""
                UPDATE anzeigen
                SET status = 'CLOSED',
                    geschlossen_am = CURRENT_TIMESTAMP
                WHERE id = ?
                """, geschlossen.getId());

        jdbcTemplate.update("""
                UPDATE anzeigen
                SET geloescht_am = CURRENT_TIMESTAMP
                WHERE id = ?
                """, geloescht.getId());

        // Unterhaltungen des Benutzers in beiden Teilnehmerrollen.
        erstelleUnterhaltung(
                aktiv.getId(), benutzerId, fremder.getId()
        );

        erstelleUnterhaltung(
                geschlossen.getId(), benutzerId, fremder.getId()
        );

        erstelleUnterhaltung(
                geloescht.getId(), benutzerId, fremder.getId()
        );

        erstelleUnterhaltung(
                fremdeAnzeige.getId(), fremder.getId(), benutzerId
        );

        // Diese Unterhaltung gehört nicht zum angemeldeten Benutzer.
        erstelleUnterhaltung(
                fremdeAnzeige.getId(),
                fremder.getId(),
                dritter.getId()
        );

        entityManager.clear();

        mvc.perform(
                        get("/api/profile/ich")
                                .with(authentication(anmeldung(benutzerId)))
                                .param("benutzerId", fremder.getId().toString())
                )
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.benutzerId")
                        .value(benutzerId))
                .andExpect(jsonPath("$.anzeigename")
                        .value("ProfilTester"))
                .andExpect(jsonPath("$.ueberMich")
                        .value("Ich entwickle Java-Backend-Anwendungen."))
                .andExpect(jsonPath("$.standort")
                        .value("Dortmund"))
                .andExpect(jsonPath("$.arbeitsweise")
                        .value("REMOTE"))

                .andExpect(jsonPath("$.githubLink")
                        .value("https://github.com/beispiel"))
                .andExpect(jsonPath("$.linkedinLink")
                        .value("https://www.linkedin.com/in/beispiel"))

                .andExpect(jsonPath("$.technologien.length()")
                        .value(2))

                .andExpect(jsonPath("$.technologien[0].id")
                        .value(ersteTechnologie.getId()))
                .andExpect(jsonPath("$.technologien[0].name")
                        .value(ersteTechnologie.getName()))

                .andExpect(jsonPath("$.technologien[1].id")
                        .value(zweiteTechnologie.getId()))
                .andExpect(jsonPath("$.technologien[1].name")
                        .value(zweiteTechnologie.getName()))

                .andExpect(jsonPath("$.statistik.aktiveAnzeigen")
                        .value(1))
                .andExpect(jsonPath("$.statistik.unterhaltungen")
                        .value(4))
                .andExpect(jsonPath("$.statistik.mitgliedSeit")
                        .value("2026-01-15"))

                .andExpect(jsonPath("$.eMail")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwort")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwortHash")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.arbeitsweisen")
                        .doesNotHaveJsonPath());
    }


//-------------------------------------------Hilfsmethoden--------------------------------------------------

    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "profil-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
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
                Set.of(technologie)
        );

        return anzeigeRepository.saveAndFlush(anzeige);

    }

    private void erstelleUnterhaltung(
            Long anzeigeId,
            Long eigentuemerId,
            Long interessentId
    ) {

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
                interessentId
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
