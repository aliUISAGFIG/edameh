package de.edameh.auth;

import de.edameh.auth.dto.AnmeldungRequest;
import de.edameh.auth.exception.UngueltigeAnmeldedatenException;
import de.edameh.auth.service.AnmeldungService;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.anyString;


public class AnmeldungServiceTest {

    private BenutzerRepository benutzerRepository;
    private PasswordEncoder passwordEncoder;

    private AnmeldungService anmeldungService;

    private static final String EMAIL = "test@example.com";

    private static final String PASSWORT = "TestPasswort123";

    private static final String DUMMY_HASH = "dummy-hash";

    private static final String ECHTER_HASH = "echter-hash";

    @BeforeEach
    void vorbreiten() {

        benutzerRepository = mock(BenutzerRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);

        when(passwordEncoder.encode(anyString()))
                .thenReturn(DUMMY_HASH);
//vor test erstellen weil der passwordencoder in Contruqtur der klasse erstellt wird
        anmeldungService
                = new AnmeldungService(benutzerRepository, passwordEncoder);

    }

    @Test
    void unbekannterBenutzerVerwendetDummyHash() {

        when(benutzerRepository.findByeMailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        // Selbst bei einem positiven Vergleich darf
        // kein unbekannter Benutzer angemeldet werden.
        when(passwordEncoder.matches(PASSWORT, DUMMY_HASH))
                .thenReturn(true);

        assertThrows(
                UngueltigeAnmeldedatenException.class,
                () -> anmeldungService.anmelden(
                        new AnmeldungRequest(EMAIL, PASSWORT)
                )
        );

        verify(passwordEncoder, times(1))
                .matches(PASSWORT, DUMMY_HASH);

        verify(passwordEncoder, times(1))
                .encode(anyString());
    }

    /**
     * Bei einem vorhandenen Benutzer muss
     * deren Passwort-Hash geprüft werden.
     */
    @Test
    void falschesPasswortVerwendetEchtenHash() {

        Benutzer benutzer = mock(Benutzer.class);

        when(benutzerRepository.findByeMailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(benutzer));


        when(benutzer.getPasswortHash())
                .thenReturn(ECHTER_HASH);


        when(passwordEncoder.matches(PASSWORT, ECHTER_HASH))
                .thenReturn(false);

        assertThrows(
                UngueltigeAnmeldedatenException.class,
                () -> anmeldungService.anmelden(
                        new AnmeldungRequest(EMAIL, PASSWORT)
                )
        );

        verify(passwordEncoder, times(1))
                .matches(PASSWORT, ECHTER_HASH);

        verify(passwordEncoder, never())
                .matches(PASSWORT, DUMMY_HASH);
    }

    @Test
    void gueltigeZugangsdatenErlaubenAnmeldung() {

        Benutzer benutzer = mock(Benutzer.class);

        when(benutzer.getId()).thenReturn(7L);

        when(benutzer.getEMail()).thenReturn(EMAIL);

        when(benutzer.getAnzeigename())
                .thenReturn("TestBenutzer");

        when(benutzer.getPasswortHash())
                .thenReturn(ECHTER_HASH);

        when(benutzerRepository.findByeMailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(benutzer));

        when(passwordEncoder.matches(PASSWORT, ECHTER_HASH))
                .thenReturn(true);

        var response = anmeldungService.anmelden(
                new AnmeldungRequest(EMAIL, PASSWORT)
        );

        assertEquals(7L, response.id());
        assertEquals(EMAIL, response.eMail());
        assertEquals("TestBenutzer", response.anzeigename());

        verify(passwordEncoder, times(1))
                .matches(PASSWORT, ECHTER_HASH);
    }








}
