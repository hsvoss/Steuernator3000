package de.steuernator.payroll;

import java.util.Objects;

/** Strukturierter Hinweis zur Berechnung (ADR 0005 Nr. 12). */
public final class Notice {

    /** Mindestens eine verwendete Rechengröße ist vorläufig. */
    public static final String PROVISIONAL_PARAMETERS = "PROVISIONAL_PARAMETERS";
    /** Elterneigenschaft wurde aus Kinderzahl/Kinderfreibeträgen abgeleitet. */
    public static final String PARENT_IMPLIED = "PARENT_IMPLIED";
    /** Rechtskreis RV/AV wurde angenommen (Berlin bis 2024). */
    public static final String LEGAL_AREA_ASSUMED = "LEGAL_AREA_ASSUMED";
    /** Erläuterung zur Auszahlung bei PKV. */
    public static final String PKV_SELF_PAYER = "PKV_SELF_PAYER";
    /** PKV, obwohl das Arbeitsentgelt unter der Jahresarbeitsentgeltgrenze liegt. */
    public static final String PKV_BELOW_JAEG = "PKV_BELOW_JAEG";
    /** Kein Arbeitgeberzuschuss zur PKV bei geringfügiger Beschäftigung. */
    public static final String PKV_NO_SUBSIDY_MINIJOB = "PKV_NO_SUBSIDY_MINIJOB";
    /** Geringfügige Beschäftigung (Pauschsteuer durch Arbeitgeber angenommen). */
    public static final String MINIJOB = "MINIJOB";
    /** Übergangsbereich (Midijob). */
    public static final String TRANSITION_ZONE = "TRANSITION_ZONE";
    /** Jahresberechnung in einem Jahr mit unterjährigem Rechtswechsel. */
    public static final String YEARLY_WITH_MIDYEAR_CHANGE = "YEARLY_WITH_MIDYEAR_CHANGE";

    private final String code;
    private final String message;

    public Notice(String code, String message) {
        this.code = Objects.requireNonNull(code, "code");
        this.message = Objects.requireNonNull(message, "message");
    }

    public String code() { return code; }
    public String message() { return message; }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Notice)) {
            return false;
        }
        Notice n = (Notice) o;
        return code.equals(n.code) && message.equals(n.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, message);
    }

    @Override
    public String toString() {
        return code + ": " + message;
    }
}
