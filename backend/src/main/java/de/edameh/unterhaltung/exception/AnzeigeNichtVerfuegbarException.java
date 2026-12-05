package de.edameh.unterhaltung.exception;

public class AnzeigeNichtVerfuegbarException extends RuntimeException {
    public AnzeigeNichtVerfuegbarException() {

      super("Diese Anzeige nimmt keine neuen Anfragen an.");

    }
}
