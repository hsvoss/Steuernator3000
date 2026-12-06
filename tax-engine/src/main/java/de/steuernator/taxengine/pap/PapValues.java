package de.steuernator.taxengine.pap;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Typkonvertierung für {@link Pap#setInput(String, Object)}. Wird vom generierten Code verwendet.
 *
 * <p>Akzeptiert werden {@link Number} (Integer, Long, Short, Byte, BigInteger, BigDecimal, Double, Float)
 * und Zeichenketten mit einer Dezimalzahl ({@code "2.9"}). Konvertierungen nach {@code int} sind nur
 * verlustfrei erlaubt (kein Nachkommaanteil, kein Überlauf).
 */
public final class PapValues {

    private PapValues() {
    }

    public static int toInt(String name, Object value) {
        BigDecimal bd = toBigDecimal(name, value);
        try {
            return bd.intValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Eingabe '" + name + "' erwartet eine Ganzzahl, erhalten: " + value, e);
        }
    }

    public static long toLong(String name, Object value) {
        BigDecimal bd = toBigDecimal(name, value);
        try {
            return bd.longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Eingabe '" + name + "' erwartet eine Ganzzahl, erhalten: " + value, e);
        }
    }

    public static double toDouble(String name, Object value) {
        if (value instanceof Double || value instanceof Float) {
            return ((Number) value).doubleValue();
        }
        return toBigDecimal(name, value).doubleValue();
    }

    public static BigDecimal toBigDecimal(String name, Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Eingabe '" + name + "' darf nicht null sein");
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return BigDecimal.valueOf(((Number) value).longValue());
        }
        if (value instanceof BigInteger) {
            return new BigDecimal((BigInteger) value);
        }
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new IllegalArgumentException("Eingabe '" + name + "' ist keine endliche Zahl: " + value);
            }
            // valueOf nutzt die kanonische Dezimaldarstellung (2.9 -> 2.9, nicht 2.899999...)
            return BigDecimal.valueOf(d);
        }
        if (value instanceof CharSequence) {
            try {
                return new BigDecimal(value.toString().trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Eingabe '" + name + "' ist keine Zahl: '" + value + "'", e);
            }
        }
        throw new IllegalArgumentException("Eingabe '" + name + "': nicht unterstützter Typ "
                + value.getClass().getName());
    }

    /** {@code true}, wenn {@code value} {@code null} oder numerisch 0 ist. */
    public static boolean isZero(Object value) {
        if (value == null) {
            return true;
        }
        try {
            return toBigDecimal("?", value).signum() == 0;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
