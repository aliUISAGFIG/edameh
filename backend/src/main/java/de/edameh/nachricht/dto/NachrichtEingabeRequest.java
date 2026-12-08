package de.edameh.nachricht.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NachrichtEingabeRequest(

        @NotBlank(message = "Bitte geben Sie eine Nachricht ein .")
        @Size(
                max = 2000 ,
              message = "Eine Nachricht darf höchstens 2000 Zeichen enthalten."
        )
        String inhalt
) {

    public NachrichtEingabeRequest {

        if (inhalt != null) {
            inhalt = inhalt.strip();
        }
    }

}
