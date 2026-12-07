package de.edameh.unterhaltung.controller;

import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.nachricht.dto.NachrichtEingabeRequest;
import de.edameh.unterhaltung.dto.UnterhaltungStartResponse;
import de.edameh.unterhaltung.dto.UnterhaltungVorschauResponse;
import de.edameh.unterhaltung.service.UnterhaltungService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UnterhaltungController {

    private final UnterhaltungService unterhaltungService;

    @PostMapping("/anzeigen/{anzeigeId:[0-9]+}/unterhaltungen")
    public ResponseEntity<UnterhaltungStartResponse> unterhaltungStarten(
            @PathVariable("anzeigeId") Long anzeigeId,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer,
            @Valid @RequestBody NachrichtEingabeRequest request
    ) {

        if (benutzer == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        var ergebnis = unterhaltungService.unterhaltungStarten(
                anzeigeId,
                benutzer.id(),
                request
        );

        HttpStatus status = ergebnis.neuErstellt()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity
                .status(status)
                .body(ergebnis.response());
    }

    @GetMapping("/unterhaltungen")
    public List<UnterhaltungVorschauResponse> eigeneUnterhaltungen(@AuthenticationPrincipal AngemeldeterBenutzer benutzerId) {

        if (benutzerId == null) {
            throw new ResponseStatusException(

                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich"
            );

        }
        return unterhaltungService.eigeneUnterhaltungen(benutzerId.id());

    }

    @GetMapping("/unterhaltungen/{id:[0-9]+}")
    @ResponseStatus(HttpStatus.OK)
    public void unterhaltungAnzeigen(
            @PathVariable("id") Long unterhaltungId,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzerId
    ){

        unterhaltungService.unterhaltungAnzeigen(unterhaltungId , benutzerId.id());

    }


}
