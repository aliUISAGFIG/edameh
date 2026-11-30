package de.edameh.anzeige.controller;

import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.dto.*;
import de.edameh.anzeige.service.AnzeigeService;
import de.edameh.auth.security.AngemeldeterBenutzer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@RestController
@RequestMapping("/api/anzeigen")
@RequiredArgsConstructor
public class AnzeigeController {

    private final AnzeigeService anzeigeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnzeigeErstelltResponse anzeigeerstellen(
            @Valid @RequestBody AnzeigeEingabeRequest request,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {

        if (benutzer == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        return anzeigeService.anzeigeerstellen(benutzer.id(), request);

    }

    @GetMapping
    public AnzeigenSeiteResponse<AnzeigeListenEintragResponse> oeffentlicheAnzeigen(
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer,
            @RequestParam(required = false) String suchbegriff,
            @RequestParam(required = false) Long kategorieId,
            @RequestParam(required = false) List<Long> technologieIds,
            @RequestParam(required = false) String standort,
            @RequestParam(required = false) Arbeitsweise arbeitsweise,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "erstelltAm,desc") String sort) {

        // Gäste haben keine Benutzer-ID.
        Long benutzerId = benutzer == null ? null : benutzer.id();

        AnzeigeFilter filter = new AnzeigeFilter(
                suchbegriff,
                kategorieId,
                technologieIds == null ? List.of() : technologieIds,
                standort,
                arbeitsweise
        );

        return anzeigeService.oeffentlicheAnzeigen(benutzerId, filter, page, size, sort);


    }

    @GetMapping("/{id:[0-9]+}")
    public AnzeigeDetailsResponse anzeigeDetails(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {

        Long benutzerId = benutzer == null ? null : benutzer.id();

        return anzeigeService.anzeigeDetails(id, benutzerId);
    }

    @PutMapping("/{id:[0-9]+}")
    @ResponseStatus(HttpStatus.OK)

    public void anzeigeBearbeiten(
            @PathVariable("id") Long id,
            @Valid @RequestBody AnzeigeEingabeRequest request,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer

    ) {

        if (benutzer == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        anzeigeService.anzeigeBearbeiten(id, benutzer.id(), request);

    }

    @GetMapping("/meine")
    public AnzeigenSeiteResponse<MeineAnzeigeListenEintragResponse> meineAnzeigen(
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer,
            @RequestParam(required = false) Anzeigenstatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "erstelltAm,desc") String sort
    ) {

        if (benutzer == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );

        }

        return anzeigeService.meineAnzeigen(benutzer.id(), status, page, size, sort);

    }

    @PostMapping("/{id:[0-9]+}/schliessen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anzeigeSchliessen(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {
        if (benutzer == null) {
            throw new ResponseStatusException(

                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        anzeigeService.anzeigeSchliessen(id, benutzer.id());

    }

    @DeleteMapping("/{id:[0-9]+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anzeigeLoeschen(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {

        if (benutzer == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich."
            );
        }

        anzeigeService.anzeigeLoeschen(id, benutzer.id());


    }

}
