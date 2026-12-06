package de.edameh.unterhaltung.dto;

import java.time.LocalDateTime;

public record UnterhaltungVorschauResponse(
        Long id,
        AnzeigeResponse anzeige,
        PersonResponse anderePerson,
        LetzteNachrichtResponse letzteNachricht,
        long ungeleseneNachrichten
) {

    public record AnzeigeResponse(
            Long id,
            String titel
    ) {
    }


    public record PersonResponse(
            Long id,
            String anzeigename
    ) {
    }


    public record LetzteNachrichtResponse(
            String inhalt,
            LocalDateTime gesendetAm
    ) {
    }
}
