package de.edameh.anzeige.dto;

/*Enthält die öffentliche infos einer Anzeige Karte */

import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.domain.Projektstand;
import de.edameh.kategorie.dto.KategorieResponse;
import de.edameh.technologie.dto.TechnologieResponse;

import java.time.LocalDateTime;
import java.util.List;
// برای نمایش یک آگهی از لیست
public record AnzeigeListenEintragResponse(
        Long id,
        String titel,
        String beschreibungKurz,
        String anzeigename,
        KategorieResponse kategorie,
        List<TechnologieResponse> technologien,
        Projektstand projektstand,
        List<Arbeitsweise> arbeitsweisen,
        String standort,
        Anzeigenstatus status,
        LocalDateTime erstelltAm

) {
}
