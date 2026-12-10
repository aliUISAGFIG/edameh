package de.edameh.nachricht.controller;

import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.nachricht.dto.NachrichtEingabeRequest;
import de.edameh.nachricht.dto.NachrichtenSeiteResponse;
import de.edameh.nachricht.service.NachrichtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/unterhaltungen/{unterhaltungId:[0-9]+}")
@RequiredArgsConstructor
public class NachrichtController {

    private final NachrichtService nachrichtService;


    @GetMapping("/nachrichten")
    public NachrichtenSeiteResponse nachrichtenLaden(
            @PathVariable("unterhaltungId") Long unterhaltungId,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size

    ) {

        if (benutzer == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        return nachrichtService.nachrichtenLaden(unterhaltungId, benutzer.id(), page, size);


    }

    @PostMapping("/nachrichten")
    @ResponseStatus(HttpStatus.CREATED)
    public void nachrichtSenden(@PathVariable("unterhaltungId") Long unterhaltungId,
                                @AuthenticationPrincipal AngemeldeterBenutzer absender,
                                @Valid @RequestBody NachrichtEingabeRequest request) {

        if (absender == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        nachrichtService.nachrichtSenden(
                unterhaltungId,
                absender.id(),
                request);

    }

    @PatchMapping("/gelesen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void nachrichtenAlsGelesenMarkieren(
            @PathVariable("unterhaltungId") Long unterhaltungId,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {

        if (benutzer == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        nachrichtService.nachrichtenAlsGelesenMarkieren(
                unterhaltungId,
                benutzer.id()
        );
    }
    
}
