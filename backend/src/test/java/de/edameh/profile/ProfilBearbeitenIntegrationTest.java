package de.edameh.profile;

import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.profile.repository.ProfilRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
public class ProfilBearbeitenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private ProfilRepository profilRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;


    private Long benutzerId;
    private Long fremderId;
    private Long profilId;
    private Long alteTechnologieId;
    private Long neueTechnologieId;
    private String email;

    @BeforeEach()
    void vorbreitung() {

        var technologies =
                technologieRepository.findAllByOrderByNameAsc();

        alteTechnologieId = technologies.get(0).getId();
        neueTechnologieId = technologies.get(1).getId();

        email = "profil-" + UUID.randomUUID() + "@example.com";

        benutzerId = neuerBenutzer(email, "Alter Name");

        fremderId = neuerBenutzer(
                "profil-" + UUID.randomUUID() + "@example.com",
                "Fremder Benutzer"
        );

        profilId = neuesProfil(benutzerId);

        neuesProfil(fremderId);

    }

    @Test
    void eigenesProfilWirdAktualisiert() throws Exception {

        mvc.perform(
                        putAnfrage(benutzerId, jsonMit(null , null))

                                // Die Benutzer-ID aus der Anfrage darf die Session-Identität nicht überschreiben.
                                .param("benutzerId", fremderId.toString())
                )
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        mvc.perform(
                        get("/api/profile/ich")
                                .with(authentication(anmeldung(benutzerId)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.benutzerId")
                        .value(benutzerId))
                .andExpect(jsonPath("$.anzeigename")
                        .value("Neuer Name"))
                .andExpect(jsonPath("$.ueberMich")
                        .value("Neue Beschreibung"))
                .andExpect(jsonPath("$.standort")
                        .value("Bochum"))
                .andExpect(jsonPath("$.arbeitsweise")
                        .value("HYBRID"))
                .andExpect(jsonPath("$.githubLink")
                        .value("https://github.com/neu"))
                .andExpect(jsonPath("$.linkedinLink")
                        .value("https://www.linkedin.com/in/neu"))
                .andExpect(jsonPath("$.technologien.length()")
                        .value(1))
                .andExpect(jsonPath("$.technologien[0].id")
                        .value(neueTechnologieId));

        // Der Benutzer-Endpoint muss ebenfalls den neuen Namen liefern.
        mvc.perform(
                        get("/api/benutzer/ich")
                                .with(authentication(anmeldung(benutzerId)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anzeigename")
                        .value("Neuer Name"))
                .andExpect(jsonPath("$.eMail")
                        .value(email));

        // Das fremde Profil darf nicht verändert werden.
        mvc.perform(
                        get("/api/profile/ich")
                                .with(authentication(anmeldung(fremderId)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anzeigename")
                        .value("Fremder Benutzer"))
                .andExpect(jsonPath("$.ueberMich")
                        .value("Alte Beschreibung"))
                .andExpect(jsonPath("$.technologien[0].id")
                        .value(alteTechnologieId));
    }

    @Test
    void optionaleFelderKoennenEntferntWerden() throws Exception {

        String json = """
                {
                  "anzeigename": "  Neuer Name  ",
                  "ueberMich": "   ",
                  "standort": "",
                  "arbeitsweise": null,
                  "githubLink": "",
                  "linkedinLink": null,
                  "technologieIds": []
                }
                """;

        mvc.perform(putAnfrage(benutzerId, json))
                .andExpect(status().isOk());

        mvc.perform(
                        get("/api/profile/ich")
                                .with(authentication(anmeldung(benutzerId)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anzeigename").value("Neuer Name"))
                .andExpect(jsonPath("$.ueberMich").value(nullValue()))
                .andExpect(jsonPath("$.standort").value(nullValue()))
                .andExpect(jsonPath("$.arbeitsweise").value(nullValue()))
                .andExpect(jsonPath("$.githubLink").value(nullValue()))
                .andExpect(jsonPath("$.linkedinLink").value(nullValue()))
                .andExpect(jsonPath("$.technologien.length()").value(0));
    }

    @Test
    void gastErhaelt401() throws Exception {

        mvc.perform(putAnfrage(null, jsonMit(null, null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("UNAUTHORIZED"));

        pruefeProfilUnveraendert();
    }

    @Test
    void fehlenderCsrfTokenErhaelt403() throws Exception {

        mvc.perform(
                        put("/api/profile/ich")
                                .with(authentication(anmeldung(benutzerId)))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(jsonMit(null , null))
                )
                .andExpect(status().isForbidden());

        pruefeProfilUnveraendert();
    }

    @Test
    void FehlendeProfileErhealt404() throws Exception {

        entferneProfil(benutzerId);

        mvc.perform(putAnfrage(benutzerId , jsonMit(null,null))).
                andExpect(status().isNotFound()).
                andExpect(jsonPath("$.code")
                        .value("NOT_FOUND"));

        mvc.perform(get("/api/benutzer/ich").
                with(authentication(anmeldung(benutzerId)))

        ).andExpect(status().isOk())
                .andExpect(jsonPath("$.anzeigename")
                        .value("Alter Name"));



    }

    @Test
    void unbekannteTechnologieErhaelt400() throws Exception {

        String json = jsonMit(
                "technologieIds",
                "[" + Long.MAX_VALUE + "]"
        );

        mvc.perform(putAnfrage(benutzerId, json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.technologieIds")
                        .exists());

        pruefeProfilUnveraendert();
    }

    @Test
    void doppelteTechnologienErhalten400() throws Exception {

        String json = jsonMit(
                "technologieIds",
                "[" + neueTechnologieId + ","
                        + neueTechnologieId + "]"
        );

        mvc.perform(putAnfrage(benutzerId, json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.technologieIds")
                        .exists());

        pruefeProfilUnveraendert();
    }

    /**
     * Liefert unterschiedliche ungültige Feldwerte.
     */
    private static Stream<Arguments> ungueltigeEingaben() {

        return Stream.of(

                Arguments.of("anzeigename", "\"Ab\""),
                Arguments.of("anzeigename", "\"   \""),

                Arguments.of(
                        "anzeigename",
                        "\"" + "a".repeat(51) + "\""
                ),

                Arguments.of(
                        "ueberMich",
                        "\"" + "a".repeat(1001) + "\""
                ),

                Arguments.of(
                        "standort",
                        "\"" + "a".repeat(121) + "\""
                ),

                Arguments.of(
                        "githubLink",
                        "\"javascript:alert(1)\""
                ),

                Arguments.of(
                        "linkedinLink",
                        "\"ftp://example.com\""
                ),

                Arguments.of(
                        "githubLink",
                        "\"https://example.com/" + "a".repeat(500) + "\""
                ),

                Arguments.of("technologieIds", "null"),

                Arguments.of(
                        "technologieIds",
                        "[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21]"
                ),

                Arguments.of("technologieIds", "[-1]"),
                Arguments.of("technologieIds", "[null]"),
                Arguments.of("arbeitsweise", "\"UNGUELTIG\"")
        );
    }

    /**
     * Ungültige Eingaben dürfen weder Benutzer noch Profil verändern.
     */
    @ParameterizedTest
    @MethodSource("ungueltigeEingaben")
    void ungueltigeEingabenErhalten400(
            String feld,
            String jsonWert
    ) throws Exception {

        mvc.perform(
                        putAnfrage(
                                benutzerId,
                                jsonMit(feld, jsonWert)
                        )
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));

        pruefeProfilUnveraendert();
    }


    //----------------------------------------Hilfsmethoden----------------------------------------------------------------
    private Long neuesProfil(Long benutzerId) {

        Long id = jdbcTemplate.queryForObject("""
                        INSERT INTO profile (
                            benutzer_id,
                            ueber_mich,
                            standort,
                            arbeitsweise,
                            github_link,
                            linkedin_link,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, ?, ?, ?,
                                CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        RETURNING id
                        """,
                Long.class,
                benutzerId,
                "Alte Beschreibung",
                "Dortmund",
                "REMOTE",
                "https://github.com/alt",
                "https://www.linkedin.com/in/alt"
        );

        jdbcTemplate.update("""
                        INSERT INTO profil_technologien (
                            profil_id,
                            technologie_id
                        )
                        VALUES (?, ?)
                        """,
                id,
                alteTechnologieId
        );

        return id;
    }


    private Long neuerBenutzer(
            String email,
            String anzeigename
    ) {

        return jdbcTemplate.queryForObject("""
                        INSERT INTO benutzer (
                            e_mail,
                            passwort_hash,
                            anzeigename,
                            erstellt_am,
                            aktualisiert_am
                        )
                        VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        RETURNING id
                        """,
                Long.class,
                email,
                "TestHash",
                anzeigename
        );
    }

    private void pruefeProfilUnveraendert() throws Exception {

        mvc.perform(
                        get("/api/profile/ich")
                                .with(authentication(anmeldung(benutzerId)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anzeigename")
                        .value("Alter Name"))
                .andExpect(jsonPath("$.ueberMich")
                        .value("Alte Beschreibung"))
                .andExpect(jsonPath("$.standort")
                        .value("Dortmund"))
                .andExpect(jsonPath("$.arbeitsweise")
                        .value("REMOTE"))
                .andExpect(jsonPath("$.githubLink")
                        .value("https://github.com/alt"))
                .andExpect(jsonPath("$.linkedinLink")
                        .value("https://www.linkedin.com/in/alt"))
                .andExpect(jsonPath("$.technologien.length()")
                        .value(1))
                .andExpect(jsonPath("$.technologien[0].id")
                        .value(alteTechnologieId));
    }

    private void entferneProfil(Long id) {

        jdbcTemplate.update("""
                DELETE FROM profil_technologien
                WHERE profil_id IN (
                    SELECT id FROM profile WHERE benutzer_id = ?
                )
                """, id);

        jdbcTemplate.update("""
                DELETE FROM profile
                WHERE benutzer_id = ?
                """, id);
    }

    private MockHttpServletRequestBuilder putAnfrage(
            Long id,
            String json
    ) throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        var anfrage = put("/api/profile/ich")
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);

        if (id != null) {
            anfrage.with(authentication(anmeldung(id)));
        }

        return anfrage;
    }

    private String jsonMit(String feld, String jsonWert) {

        Map<String, String> felder = new HashMap<>(Map.of(
                "anzeigename", "\"Neuer Name\"",
                "ueberMich", "\"Neue Beschreibung\"",
                "standort", "\"Bochum\"",
                "arbeitsweise","\"HYBRID\"",
                "githubLink", "\"https://github.com/neu\"",
                "linkedinLink", "\"https://www.linkedin.com/in/neu\"",
                "technologieIds", "[" + neueTechnologieId + "]"
        ));

        if (feld != null) {
            felder.put(feld, jsonWert);
        }

        return felder.entrySet()
                .stream()
                .map(eintrag ->
                        "\"" + eintrag.getKey() + "\":"
                                + eintrag.getValue())
                .collect(Collectors.joining(",", "{", "}"));
    }

    private UsernamePasswordAuthenticationToken anmeldung(Long id) {

        return UsernamePasswordAuthenticationToken.authenticated(
                new AngemeldeterBenutzer(id),
                null,
                List.of()
        );
    }


    @AfterEach
    void aufraeumen() {

        for (Long id : new Long[]{benutzerId, fremderId}) {

            if (id == null) {
                continue;
            }

            entferneProfil(id);

            jdbcTemplate.update(
                    "DELETE FROM benutzer WHERE id = ?",
                    id
            );
        }
    }


}

