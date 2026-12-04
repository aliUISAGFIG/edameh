package de.edameh.profile.dto;

import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.technologie.dto.TechnologieResponse;

import java.util.List;

public record OeffentlichesProfilResponse(
        Long benutzerId,
        String anzeigename,
        String ueberMich,
        String standort,
        Arbeitsweise arbeitsweise,
        String githubLink,
        String linkedinLink,
        List<TechnologieResponse> technologien
) {
}
