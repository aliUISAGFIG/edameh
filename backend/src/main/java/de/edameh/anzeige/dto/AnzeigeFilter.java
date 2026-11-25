package de.edameh.anzeige.dto;

import de.edameh.anzeige.domain.Arbeitsweise;

import java.util.List;

public record AnzeigeFilter(
        String suchbegriff,
        Long kategorieId,
        List<Long> technologieIds,
        String standort,
        Arbeitsweise arbeitsweise

) {
}
