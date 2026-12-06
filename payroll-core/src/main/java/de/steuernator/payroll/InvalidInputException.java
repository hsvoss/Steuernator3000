package de.steuernator.payroll;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Fachlich ungültige Eingabe (API: 400 {@code VALIDATION_FAILED}), z. B. Faktor außerhalb Steuerklasse IV,
 * fehlender PV-Anteil der PKV-Prämie bei Arbeitgeberzuschuss oder zu viele Kurvenpunkte.
 */
public final class InvalidInputException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final transient List<FieldError> errors;

    public InvalidInputException(List<FieldError> errors) {
        super(describe(errors));
        this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
    }

    public static InvalidInputException of(String field, String message) {
        return new InvalidInputException(Collections.singletonList(new FieldError(field, message)));
    }

    public List<FieldError> errors() {
        return errors;
    }

    private static String describe(List<FieldError> errors) {
        if (errors == null || errors.isEmpty()) {
            throw new IllegalArgumentException("errors darf nicht leer sein");
        }
        StringBuilder sb = new StringBuilder("Ungültige Eingabe: ");
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) {
                sb.append("; ");
            }
            sb.append(errors.get(i));
        }
        return sb.toString();
    }

    /** Fehler zu einem Feld (Pfad wie in der API, z. B. {@code healthInsurance.privateMonthlyCarePremiumCents}). */
    public static final class FieldError {
        private final String field;
        private final String message;

        public FieldError(String field, String message) {
            this.field = Objects.requireNonNull(field, "field");
            this.message = Objects.requireNonNull(message, "message");
        }

        public String field() { return field; }
        public String message() { return message; }

        /** Kopie mit Präfix, z. B. {@code baseRequest.}. */
        public FieldError withPrefix(String prefix) {
            return new FieldError(prefix + field, message);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof FieldError)) {
                return false;
            }
            FieldError e = (FieldError) o;
            return field.equals(e.field) && message.equals(e.message);
        }

        @Override
        public int hashCode() {
            return Objects.hash(field, message);
        }

        @Override
        public String toString() {
            return field + ": " + message;
        }
    }
}
