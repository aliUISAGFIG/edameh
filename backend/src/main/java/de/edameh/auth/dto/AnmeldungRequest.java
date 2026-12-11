package de.edameh.auth.dto;

import de.edameh.common.validation.Utf8MaxBytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnmeldungRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String eMail,

        @NotBlank
        @Size(min = 8, max = 100)
        @Utf8MaxBytes(72)
        String passwort
                              )
{


}
