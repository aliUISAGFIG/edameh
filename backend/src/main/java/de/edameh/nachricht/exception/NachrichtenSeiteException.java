package de.edameh.nachricht.exception;

import lombok.Getter;


@Getter
public class NachrichtenSeiteException extends RuntimeException {

    private final String feld;


    public NachrichtenSeiteException(String feld , String nachricht) {

        super(nachricht);
        this.feld = feld;

    }
}
