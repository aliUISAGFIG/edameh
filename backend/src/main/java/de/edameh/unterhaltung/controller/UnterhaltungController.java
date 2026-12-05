package de.edameh.unterhaltung.controller;

import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.unterhaltung.dto.UnterhaltungStartResponse;
import de.edameh.unterhaltung.service.UnterhaltungService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UnterhaltungController {

    private final UnterhaltungService unterhaltungService;

    @PostMapping("/anzeigen/{anzeigeId:[0-9]+}/unterhaltungen")
    public ResponseEntity<UnterhaltungStartResponse> unterhaltungStarten(
            @PathVariable("anzeigeId") Long anzeigeId,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {

        if (benutzer == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        var ergebnis = unterhaltungService.unterhaltungStarten(
                anzeigeId,
                benutzer.id()
        );

        HttpStatus status = ergebnis.neuErstellt()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity
                .status(status)
                .body(ergebnis.response());
    }


}
