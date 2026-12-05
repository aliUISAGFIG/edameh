package de.edameh.profile.controller;


import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.profile.dto.EigenesProfilResponse;
import de.edameh.profile.dto.OeffentlichesProfilResponse;
import de.edameh.profile.dto.ProfilEingabeRequest;
import de.edameh.profile.service.ProfilService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController()
@RequiredArgsConstructor
@RequestMapping("/api/profile")
public class ProfilController {

    private final ProfilService profilService;

    @GetMapping("/ich")
    public EigenesProfilResponse eigenesProfil(
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer
    ) {
        if (benutzer == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich"
            );

        }

        return profilService.eigenesProfil(benutzer.id());

    }

    @PutMapping("/ich")
    @ResponseStatus(HttpStatus.OK)
    public void eigenesProfilBearbeiten(
            @AuthenticationPrincipal AngemeldeterBenutzer benutzer,
            @Valid @RequestBody ProfilEingabeRequest request
    ) {

        if (benutzer == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Anmeldung erforderlich"
            );


        }
        profilService.eigenesProfilBearbeiten(benutzer.id(), request);

    }

    @GetMapping("/{benutzerId:[0-9]+}")
    public OeffentlichesProfilResponse oeffentlichesProfil
            (@PathVariable("benutzerId") Long benutzerId) {

        return profilService.oeffentlichesProfil(benutzerId);


    }


}