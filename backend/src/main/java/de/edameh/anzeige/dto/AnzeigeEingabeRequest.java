package de.edameh.anzeige.dto;

import de.edameh.anzeige.domain.Anzeigenstatus;
import de.edameh.anzeige.domain.Anzeigentyp;
import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.anzeige.domain.Projektstand;

import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.util.Set;
public record AnzeigeEingabeRequest(
        @NotBlank
        @Size(min = 5, max = 120)
        String titel,

        @NotBlank
        @Size(min = 20, max = 5000)
        String beschreibung,

        @NotNull
        Anzeigentyp anzeigentyp,

        @NotNull
        @Positive
        Long kategorieId,

        @NotNull
        Projektstand projektstand,

        @NotEmpty
        Set<@NotNull Arbeitsweise> arbeitsweisen,

        @Size(max = 120)
        String standort,

        @URL
        @Size(max = 500)
        String projektlink,

        @NotEmpty
        @Size(max = 10)
        Set<@NotNull @Positive Long> technologieIds,

        @Null(message = "Der Eigentümer wird aus der Session bestimmt.")
        Long eigentuemerId,

        @Null(message = "Der Status darf nicht direkt geändert werden.")
        Anzeigenstatus status

) {
}
