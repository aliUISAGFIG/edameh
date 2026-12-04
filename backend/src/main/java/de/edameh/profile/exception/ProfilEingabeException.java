package de.edameh.profile.exception;

import lombok.Getter;

import java.util.Map;

@Getter
public class ProfilEingabeException extends RuntimeException {

  private final Map<String,String> fieldErrors;

    public ProfilEingabeException(String feld , String nachricht ) {

        super("Die Eingabedaten sind ungültig.");
        this.fieldErrors = Map.of(feld , nachricht);
    }

}
