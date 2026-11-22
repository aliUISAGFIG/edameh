package de.edameh.anzeige.controller;

import de.edameh.anzeige.dto.AnzeigeErstellenRequest;
import de.edameh.anzeige.dto.AnzeigeErstelltResponse;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.security.AngemeldeterBenutzer;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/anzeigen")
@RequiredArgsConstructor
public class AnzeigeController {

    private final AnzeigeService anzeigeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnzeigeErstelltResponse anzeigeerstellen (
            @Valid @RequestBody AnzeigeErstellenRequest request,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
            ){

        if (benutzer == null){
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED ,
                    "Anmeldung erforderlich."
            );
        }

        return anzeigeService.anzeigeerstellen(benutzer.id(), request);

    }



}
