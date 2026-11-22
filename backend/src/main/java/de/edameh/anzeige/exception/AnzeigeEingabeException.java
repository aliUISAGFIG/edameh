package de.edameh.anzeige.exception;

import java.util.Map;

public class AnzeigeEingabeException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public AnzeigeEingabeException(String field, String nachricht) {

        super("Die Eingabedaten sind ungültig.");


        this.fieldErrors = Map.of(field, nachricht);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
