package de.edameh.anzeige.dto;

import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.domain.Projektstand;
import de.edameh.kategorie.dto.KategorieResponse;
import de.edameh.technologie.dto.TechnologieResponse;

import java.time.LocalDateTime;
import java.util.List;

public record MeineAnzeigeListenEintragResponse(

        Long id,
        String titel,
        String beschreibungKurz,
        KategorieResponse kategorie,
        List<TechnologieResponse> technologien,
        Projektstand projektstand,
        List<Arbeitsweise> arbeitsweisen,
        String standort,
        Anzeigenstatus status,
        LocalDateTime erstelltAm
) {
}
