package de.edameh.profile.dto;

import de.edameh.anzeige.domain.Arbeitsweise;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;

import java.util.List;

public record ProfilEingabeRequest(

        @NotBlank
        @Size(min = 3, max = 50)
        String anzeigename,

        @Size(max = 1000)
        String ueberMich,

        @Size(max = 120)
        String standort,

        Arbeitsweise arbeitsweise,

        @URL(
                regexp = "(?i)https?://[^\\s]+",
                message = "Nur gültige HTTP- oder HTTPS-URLs sind erlaubt."
        )
        @Size(max = 500)
        String githubLink,

        @URL(
                regexp = "(?i)https?://[^\\s]+",
                message = "Nur gültige HTTP- oder HTTPS-URLs sind erlaubt."
        )
        @Size(max = 500)
        String linkedinLink,

        @NotNull
        @Size(max = 20)
        List<@NotNull @Positive Long> technologieIds
        //weil wir bei ähnliche eingaben, 400 werfen wollen deswegen kein Set, sondern List

) {


    public ProfilEingabeRequest {
        anzeigename = textNormalisiere(anzeigename);
        ueberMich = textNormalisiere(ueberMich);
        standort = textNormalisiere(standort);
        githubLink = textNormalisiere(githubLink);
        linkedinLink = textNormalisiere(linkedinLink);
    }


    private static String textNormalisiere(String text) {

        if (text == null || text.isBlank()) {

            return null;
        }
        return text.strip();

    }


}
