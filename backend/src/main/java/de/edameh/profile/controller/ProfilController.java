package de.edameh.profile.controller;


import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.profile.dto.EigenesProfilResponse;
import de.edameh.profile.service.ProfilService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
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


}
