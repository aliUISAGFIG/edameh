package de.edameh.auth.service;

import de.edameh.auth.dto.AnmeldungRequest;
import de.edameh.auth.exception.UngueltigeAnmeldedatenException;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.dto.BenutzerResponse;
import de.edameh.benutzer.repository.BenutzerRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class AnmeldungService {

    private final BenutzerRepository benutzerRepository;
    private final PasswordEncoder passwordEncoder;

    private final String dummyPasswortHash;

    public AnmeldungService( BenutzerRepository benutzerRepository ,
                             PasswordEncoder passwordEncoder ){
    this.benutzerRepository = benutzerRepository;
    this.passwordEncoder = passwordEncoder;

    this.dummyPasswortHash = passwordEncoder.encode(
            UUID.randomUUID().toString()
    );
    }

    //das passwort encoden für sicherheitgründen müssen immer durchgeführt werden ob Email exsistiert or not
    @Transactional(readOnly = true)
    public BenutzerResponse anmelden(AnmeldungRequest request) {

        Benutzer benutzer = benutzerRepository
                .findByeMailIgnoreCase(request.eMail())
                .orElse(null);


        String passwortHash = benutzer != null
                ? benutzer.getPasswortHash()
                : dummyPasswortHash;


        boolean passwortKorrekt = passwordEncoder.matches(
                request.passwort(),
                passwortHash
        );
        if (!passwortKorrekt || benutzer == null) {

            throw new UngueltigeAnmeldedatenException();
        }
        return new BenutzerResponse(
                benutzer.getId(),
                benutzer.getEMail(),
                benutzer.getAnzeigename()
        );

    }

}
