package de.edameh.anzeige.dto;

//Wenn User auf eine AAnzeige geht

import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Anzeigentyp;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.domain.Projektstand;
import de.edameh.kategorie.dto.KategorieResponse;
import de.edameh.technologie.dto.TechnologieResponse;

import java.time.LocalDateTime;
import java.util.List;

public record AnzeigeDetailsResponse(

        Long id,
        EigentuemerResponse eigentuemer,
        KategorieResponse kategorie,
        String titel,
        String beschreibung,
        Anzeigentyp anzeigentyp,
        Projektstand projektstand,
        List<Arbeitsweise> arbeitsweisen,
        String standort,
        String projektlink,
        Anzeigenstatus status,
        List<TechnologieResponse> technologien,
        LocalDateTime erstelltAm,
        LocalDateTime aktualisiertAm

) {



    public record EigentuemerResponse(
            Long id,
            String anzeigename
    ) {

    }


}
