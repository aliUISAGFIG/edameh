package de.edameh.nachricht.dto;

import java.time.LocalDateTime;

public record NachrichtResponse(
        Long id,
        PersonResponse absender,
        String inhalt,
        LocalDateTime gesendetAm,
        boolean gelesen

) {

    public record PersonResponse(
            Long id,
            String anzeigename
    ) {
    }
}
