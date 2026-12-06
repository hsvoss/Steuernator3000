package de.steuernator.taxengine.pap;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Gemeinsame Schnittstelle aller aus BMF-PAP-XML generierten Klassen
 * (Paket {@code de.steuernator.taxengine.pap.generated}).
 *
 * <p>Ein- und Ausgabenamen sind die Original-PAP-Variablennamen (z. B. {@code RE4}, {@code STKL},
 * {@code LSTLZZ}); Geldbeträge sind – wie im PAP – in Cent. Implementierungen halten Zustand und sind
 * nicht threadsicher: pro Berechnung eine neue Instanz verwenden.
 */
public interface Pap {

    /** Name des PAP laut XML ({@code PAP/@name}), z. B. {@code Lohnsteuer2026}. */
    String papName();

    /** Namen aller Eingabeparameter (INPUTS) in XML-Reihenfolge. */
    Set<String> inputNames();

    /**
     * Setzt einen Eingabeparameter. Der Wert wird in den deklarierten Typ ({@code int}, {@code double},
     * {@code BigDecimal}) konvertiert, siehe {@link PapValues}.
     *
     * @throws IllegalArgumentException bei unbekanntem Namen oder nicht konvertierbarem Wert
     */
    void setInput(String name, Object value);

    /** Führt den Programmablaufplan (MAIN) aus. */
    void calculate();

    /**
     * Liefert einen Ausgabeparameter; {@code int}-Ausgaben werden als {@link BigDecimal} geliefert.
     *
     * @throws IllegalArgumentException bei unbekanntem Namen
     */
    BigDecimal getOutput(String name);

    /** Namen aller Ausgabeparameter (OUTPUTS aller Gruppen, z. B. STANDARD und DBA). */
    Set<String> outputNames();
}
