package de.steuernator.taxengine;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import de.steuernator.taxengine.pap.Pap;
import de.steuernator.taxengine.pap.PapValues;

/**
 * Öffentliche Fassade der Lohnsteuerberechnung (Lohnsteuer, Solidaritätszuschlag,
 * Bemessungsgrundlage Kirchensteuer) auf Basis der generierten BMF-Programmablaufpläne.
 *
 * <p>Threadsicher: pro Aufruf wird eine neue PAP-Instanz erzeugt.
 */
public final class LohnsteuerEngine {

    private final PapRegistry registry;

    /** Engine mit der Standard-Registry ({@link PapRegistry#standard()}). */
    public LohnsteuerEngine() {
        this(PapRegistry.standard());
    }

    public LohnsteuerEngine(PapRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /** {@code true}, wenn für den Lohnzahlungszeitraum ein PAP vorliegt. */
    public boolean isAvailable(YearMonth period) {
        return registry.isAvailable(period);
    }

    /** Alle bekannten PAP-Versionen (auch nicht verfügbare), chronologisch. */
    public List<PapVersion> versions() {
        return registry.versions();
    }

    /**
     * Berechnet Lohnsteuer, Soli und KiSt-Bemessungsgrundlage für einen Lohnzahlungszeitraum.
     *
     * @param period    Lohnzahlungszeitraum (bestimmt die PAP-Version)
     * @param papInputs Eingaben mit Original-PAP-Namen ({@code LZZ}, {@code RE4} in Cent, {@code STKL}, ...).
     *                  Nicht angegebene Eingaben behalten den PAP-Default. Eingaben, die die gewählte
     *                  PAP-Version nicht kennt, werden ignoriert, sofern ihr Wert {@code null}/0 ist.
     * @throws PapNotAvailableException wenn für {@code period} kein PAP vorliegt
     * @throws IllegalArgumentException bei unbekannter Eingabe mit Wert ungleich 0 oder nicht
     *                                  konvertierbarem Wert
     */
    public LohnsteuerResult calculate(YearMonth period, Map<String, Object> papInputs) {
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(papInputs, "papInputs");
        Pap pap = registry.newInstance(period);

        List<String> rejected = new ArrayList<>();
        for (Map.Entry<String, Object> e : papInputs.entrySet()) {
            String name = e.getKey();
            if (pap.inputNames().contains(name)) {
                if (e.getValue() == null) {
                    throw new IllegalArgumentException("Eingabe '" + name + "' darf nicht null sein");
                }
                pap.setInput(name, e.getValue());
            } else if (!PapValues.isZero(e.getValue())) {
                rejected.add(name + "=" + e.getValue());
            }
        }
        if (!rejected.isEmpty()) {
            throw new IllegalArgumentException("PAP " + pap.papName() + " (Zeitraum " + period
                    + ") kennt folgende Eingaben nicht, Wert ist aber nicht 0: " + rejected);
        }

        pap.calculate();

        Map<String, BigDecimal> raw = new LinkedHashMap<>();
        for (String out : pap.outputNames()) {
            raw.put(out, pap.getOutput(out));
        }
        return new LohnsteuerResult(cents(raw, "LSTLZZ"), cents(raw, "SOLZLZZ"), cents(raw, "BK"),
                pap.papName(), raw);
    }

    private static long cents(Map<String, BigDecimal> raw, String name) {
        BigDecimal v = raw.get(name);
        if (v == null) {
            throw new IllegalStateException("PAP liefert keine Ausgabe " + name);
        }
        try {
            return v.longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalStateException("Ausgabe " + name + " ist kein ganzzahliger Centbetrag: " + v, e);
        }
    }
}
