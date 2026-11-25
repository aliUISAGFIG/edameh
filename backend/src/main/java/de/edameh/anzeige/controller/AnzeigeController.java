package de.edameh.anzeige.controller;

import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.dto.AnzeigeErstellenRequest;
import de.edameh.anzeige.dto.AnzeigeErstelltResponse;
import de.edameh.anzeige.dto.AnzeigeFilter;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.anzeige.dto.AnzeigenSeiteResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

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

    @GetMapping
    public AnzeigenSeiteResponse oeffentlicheAnzeigen(
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer,
            @RequestParam(required = false) String suchbegriff,
            @RequestParam(required = false) Long kategorieId,
            @RequestParam(required = false) List<Long> technologieIds,
            @RequestParam(required = false) String standort,
            @RequestParam(required = false) Arbeitsweise arbeitsweise,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "erstelltAm,desc") String sort){

        // Gäste haben keine Benutzer-ID.
        Long benutzerId = benutzer == null ? null : benutzer.id();

        AnzeigeFilter filter = new AnzeigeFilter(
                suchbegriff,
                kategorieId,
                technologieIds == null ? List.of() : technologieIds,
                standort,
                arbeitsweise
        );
        
        return anzeigeService.oeffentlicheAnzeigen(benutzerId , filter,  page , size , sort);


    }
    
}
