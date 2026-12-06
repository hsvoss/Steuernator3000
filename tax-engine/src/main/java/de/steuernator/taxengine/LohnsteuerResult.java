package de.steuernator.taxengine;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Unveränderliches Ergebnis einer PAP-Berechnung für einen Lohnzahlungszeitraum (Beträge in Cent). */
public final class LohnsteuerResult {

    private final long incomeTaxCents;
    private final long solidaritySurchargeCents;
    private final long churchTaxBaseCents;
    private final String papName;
    private final Map<String, BigDecimal> rawOutputs;

    public LohnsteuerResult(long incomeTaxCents, long solidaritySurchargeCents, long churchTaxBaseCents,
                            String papName, Map<String, BigDecimal> rawOutputs) {
        this.incomeTaxCents = incomeTaxCents;
        this.solidaritySurchargeCents = solidaritySurchargeCents;
        this.churchTaxBaseCents = churchTaxBaseCents;
        this.papName = Objects.requireNonNull(papName, "papName");
        this.rawOutputs = Collections.unmodifiableMap(new LinkedHashMap<>(rawOutputs));
    }

    /** Lohnsteuer für den Lohnzahlungszeitraum ({@code LSTLZZ}) in Cent. */
    public long incomeTaxCents() { return incomeTaxCents; }

    /** Solidaritätszuschlag für den Lohnzahlungszeitraum ({@code SOLZLZZ}) in Cent. */
    public long solidaritySurchargeCents() { return solidaritySurchargeCents; }

    /** Bemessungsgrundlage der Kirchenlohnsteuer ({@code BK}) in Cent. */
    public long churchTaxBaseCents() { return churchTaxBaseCents; }

    /** Name des verwendeten PAP laut XML ({@code PAP/@name}), z. B. {@code Lohnsteuer2022MaiBig}. */
    public String papName() { return papName; }

    /** Alle Ausgaben des PAP (Original-Namen, Cent), unveränderlich. */
    public Map<String, BigDecimal> rawOutputs() { return rawOutputs; }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LohnsteuerResult)) {
            return false;
        }
        LohnsteuerResult that = (LohnsteuerResult) o;
        return incomeTaxCents == that.incomeTaxCents && solidaritySurchargeCents == that.solidaritySurchargeCents
                && churchTaxBaseCents == that.churchTaxBaseCents && papName.equals(that.papName)
                && rawOutputs.equals(that.rawOutputs);
    }

    @Override
    public int hashCode() {
        return Objects.hash(incomeTaxCents, solidaritySurchargeCents, churchTaxBaseCents, papName, rawOutputs);
    }

    @Override
    public String toString() {
        return "LohnsteuerResult[" + papName + ", LSTLZZ=" + incomeTaxCents + ", SOLZLZZ="
                + solidaritySurchargeCents + ", BK=" + churchTaxBaseCents + "]";
    }
}
