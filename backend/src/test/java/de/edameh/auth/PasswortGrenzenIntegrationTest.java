package de.edameh.auth;

import de.edameh.benutzer.repository.BenutzerRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class PasswortGrenzenIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BenutzerRepository benutzerRepository;

    //passwort beispiele knapp wegen Boundary Value Analysis
    static Stream<String> gueltigePasswoerter() {

        return Stream.of(
                "a".repeat(72),
                "ä".repeat(36),
                "😀".repeat(18)
        );
    }

    static Stream<String> ungueltigePasswoerter() {

        return Stream.of(
                "a".repeat(73),
                "ä".repeat(37),
                "😀".repeat(19),
                "  ".repeat(8)
        );
    }

    @ParameterizedTest
    @MethodSource("gueltigePasswoerter")
    void passwortMit72BytesIstErlaubt(
            String passwort
    ) throws Exception {

        String email = neueEmail();

        registrieren(email, passwort, passwort)

                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eMail").value(email));

        assertTrue(
                benutzerRepository.existsByeMailIgnoreCase(email)
        );

        anmelden(email, passwort)

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eMail").value(email));
    }


    @ParameterizedTest
    @MethodSource("ungueltigePasswoerter")
    void ungueltigesPasswortErhaelt400(
            String passwort
    ) throws Exception {

        String email = neueEmail();

        registrieren(email, passwort, passwort)

                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.passwort")
                        .exists())
                .andExpect(jsonPath("$.fieldErrors.passwortBestaetigung")
                        .exists());

        assertFalse(
                benutzerRepository.existsByeMailIgnoreCase(email)
        );

        anmelden(email, passwort)

                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.passwort")
                        .exists());
    }

    @Test
    void zuLangePasswortBestaetigungErhaelt400()
            throws Exception {

        String email = neueEmail();

        registrieren(
                email,
                "SicheresTestPasswort",
                "a".repeat(73)
        )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.passwortBestaetigung")
                        .exists());

        assertFalse(
                benutzerRepository.existsByeMailIgnoreCase(email)
        );
    }

    @Test
    void ungueltigeZugangsdatenErhaltenGleichenFehler()
            throws Exception {

        String email = neueEmail();
        String passwort = "RichtigesPasswort123";

        registrieren(email, passwort, passwort)
                .andExpect(status().isCreated());

        anmelden(email, "FalschesPasswort123")

                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message")
                        .value("Email oder Passwort ist falsch."));

        anmelden(neueEmail(), "FalschesPasswort123")

                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message")
                        .value("Email oder Passwort ist falsch."));
    }


    //-----------------------------------------------Hilfsmethoden----------------------------------------------------------
    private String neueEmail() {

        return "password-test-"
                + UUID.randomUUID()
                + "@example.com";

    }

    private Cookie csrfErsteller() throws Exception {

        Cookie csrf = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrf);

        return csrf;
    }

    private ResultActions registrieren(
            String email,
            String passwort,
            String bestaetigung
    ) throws Exception {
        Cookie csrf = csrfErsteller();

        String json = """
                {
                    "eMail": "%s",
                    "anzeigename": "PasswordTester",
                    "passwort": "%s",
                    "passwortBestaetigung": "%s"
                }
                """.formatted(
                email,
                passwort,
                bestaetigung
        );

        return mvc.perform(
                post("/api/registrierung")
                        .cookie(csrf)
                        .header(
                                "X-XSRF-TOKEN",
                                csrf.getValue()
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
        );
    }

    private ResultActions anmelden(
            String email,
            String passwort
    ) throws Exception {

        Cookie csrf = csrfErsteller();

        String json = """
                {
                    "eMail": "%s",
                    "passwort": "%s"
                }
                """.formatted(email, passwort);

        return mvc.perform(
                post("/api/anmeldung")
                        .cookie(csrf)
                        .header(
                                "X-XSRF-TOKEN",
                                csrf.getValue()
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
        );
    }


}
