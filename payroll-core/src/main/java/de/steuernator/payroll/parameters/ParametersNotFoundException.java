package de.steuernator.payroll.parameters;

import java.time.YearMonth;

/** Für den Monat sind keine Rechengrößen hinterlegt (API: 404 {@code NOT_FOUND}). */
public final class ParametersNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final YearMonth month;

    public ParametersNotFoundException(YearMonth month) {
        super("Keine Rechengrößen der Sozialversicherung für " + month + " hinterlegt");
        this.month = month;
    }

    public YearMonth month() {
        return month;
    }
}
