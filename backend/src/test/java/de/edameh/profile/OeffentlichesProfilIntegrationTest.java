package de.edameh.profile;

import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.profile.domain.Profil;
import de.edameh.profile.repository.ProfilRepository;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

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
@Transactional
@AutoConfigureMockMvc
public class OeffentlichesProfilIntegrationTest
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private ProfilRepository profilRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private EntityManager entityManager;


    private Long benutzerId;
    private Long fremderId;

    private Long ersteTechnologieId;
    private Long zweiteTechnologieId;

    private String ersteTechnologieName;
    private String zweiteTechnologieName;

    @BeforeEach
    void vorbreitung() {

        Benutzer benutzer = neuerBenutzer("Java Entwickler");
        Benutzer fremder = neuerBenutzer("Anderer Benutzer");

        benutzerId = benutzer.getId();
        fremderId = fremder.getId();

        var technologien = technologieRepository.findAllByOrderByNameAsc();

        var ersteTechnologie = technologien.get(0);
        var zweiteTechnologie = technologien.get(1);

        ersteTechnologieId = ersteTechnologie.getId();
        zweiteTechnologieId = zweiteTechnologie.getId();

        ersteTechnologieName = ersteTechnologie.getName();
        zweiteTechnologieName = zweiteTechnologie.getName();

        Profil profil = new Profil(benutzer);

        profil.bearbeiten(
                "Ich entwickle Java-Backend-Anwendungen.",
                "Dortmund",
                Arbeitsweise.REMOTE,
                "https://github.com/beispiel",
                "https://www.linkedin.com/in/beispiel",
                Set.of(zweiteTechnologie, ersteTechnologie)
        );

        profilRepository.saveAndFlush(profil);
        profilRepository.saveAndFlush(new Profil(fremder));

        entityManager.clear();

    }

    @ParameterizedTest
    @ValueSource(strings = {"GAST", "FREMDER", "EIGENTUEMER"})
    void oeffentlichesProfilIstSichtbar(String rolle)
            throws Exception {

        var anfrage = get("/api/profile/{benutzerId}", benutzerId);

        if ("FREMDER".equals(rolle)) {

            anfrage.with(authentication(anmeldung(fremderId)));

        } else if ("EIGENTUEMER".equals(rolle)) {

            anfrage.with(authentication(anmeldung(benutzerId)));
        }

        mvc.perform(anfrage)
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.benutzerId")
                        .value(benutzerId))

                .andExpect(jsonPath("$.anzeigename")
                        .value("Java Entwickler"))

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
                        .value(ersteTechnologieId))

                .andExpect(jsonPath("$.technologien[0].name")
                        .value(ersteTechnologieName))

                .andExpect(jsonPath("$.technologien[1].id")
                        .value(zweiteTechnologieId))

                .andExpect(jsonPath("$.technologien[1].name")
                        .value(zweiteTechnologieName))

                // Private Daten dürfen nicht ausgegeben werden.
                .andExpect(jsonPath("$.eMail")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.email")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.passwort")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.passwortHash")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.statistik")
                        .doesNotHaveJsonPath())

                .andExpect(jsonPath("$.benutzer")
                        .doesNotHaveJsonPath());
    }


    @Test
    void leeresProfilIstSichtbar() throws Exception {
        mvc.perform(get("/api/profile/{benutzerId}", fremderId))
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.benutzerId")
                        .value(fremderId))

                .andExpect(jsonPath("$.anzeigename")
                        .value("Anderer Benutzer"))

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

                .andExpect(jsonPath("$.statistik")
                        .doesNotHaveJsonPath());

    }

    @Test
    void unbekannterBenutzerErhaelt404() throws Exception {

        mvc.perform(get("/api/profile/{benutzerId}", Long.MAX_VALUE)
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));

    }

    @Test
    void fehlendesProfilErhaelt404() throws Exception {

        Benutzer beispielBenutzer = neuerBenutzer("hatKeinProfile");

        mvc.perform(get("/api/profile/{benutzerId}", beispielBenutzer.getId())).
                andExpect(status().isNotFound()).
                andExpect(jsonPath("$.code").value("NOT_FOUND"));

    }

    @Test
    void eigenesProfilBleibtGeschuetzt() throws Exception {

        mvc.perform(get("/api/profile/ich"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));
    }

    @Test
    void profilAenderungenSindOeffentlichSichtbar()
            throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        String json = """
                {
                  "anzeigename": "Spring Entwickler",
                  "ueberMich": "Ich lerne Spring Boot.",
                  "standort": "Bochum",
                  "arbeitsweise": "HYBRID",
                  "technologieIds": []
                }
                """;

        mvc.perform(
                        put("/api/profile/ich")
                                .with(authentication(anmeldung(benutzerId)))
                                .cookie(csrf)
                                .header("X-XSRF-TOKEN", csrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();

        // Die öffentliche Ansicht wird ohne Anmeldung abgerufen.
        mvc.perform(
                        get("/api/profile/{benutzerId}", benutzerId)
                )
                .andExpect(status().isOk())

                .andExpect(jsonPath("$.anzeigename")
                        .value("Spring Entwickler"))

                .andExpect(jsonPath("$.ueberMich")
                        .value("Ich lerne Spring Boot."))

                .andExpect(jsonPath("$.standort")
                        .value("Bochum"))

                .andExpect(jsonPath("$.arbeitsweise")
                        .value("HYBRID"))

                .andExpect(jsonPath("$.technologien.length()")
                        .value(0))

                .andExpect(jsonPath("$.githubLink")
                        .value(nullValue()))

                .andExpect(jsonPath("$.linkedinLink")
                        .value(nullValue()))

                .andExpect(jsonPath("$.statistik")
                        .doesNotHaveJsonPath());
    }





    //---------------------------------------------Hilfsmethoden-------------------------------------------------------
    private Benutzer neuerBenutzer(String anzeigename) {

        return benutzerRepository.saveAndFlush(
                new Benutzer(
                        "profil-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        anzeigename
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
}
