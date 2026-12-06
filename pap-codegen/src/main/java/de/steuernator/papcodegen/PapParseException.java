package de.steuernator.papcodegen;

/** Fehler beim Einlesen eines PAP-XML (unbekanntes Element, fehlendes Attribut, ...). */
public final class PapParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PapParseException(String message) {
        super(message);
    }

    public PapParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
