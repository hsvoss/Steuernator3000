package de.steuernator.taxengine;

import java.time.YearMonth;

/**
 * Für den Lohnzahlungszeitraum liegt kein Programmablaufplan vor (fachlicher Fehler, API: 422
 * {@code PAP_NOT_AVAILABLE}). Es wird bewusst nicht geschätzt.
 */
public final class PapNotAvailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final YearMonth period;
    private final String papName;

    public PapNotAvailableException(YearMonth period) {
        this(period, null);
    }

    public PapNotAvailableException(YearMonth period, String papName) {
        super("Kein Programmablaufplan für " + period + " verfügbar"
                + (papName == null ? "" : " (benötigt: " + papName + ")"));
        this.period = period;
        this.papName = papName;
    }

    /** Angefragter Lohnzahlungszeitraum. */
    public YearMonth period() {
        return period;
    }

    /** Name der fehlenden PAP-Version, falls bekannt (z. B. {@code Lohnsteuer2024}), sonst {@code null}. */
    public String papName() {
        return papName;
    }
}
