package de.steuernator.payroll;

import java.math.BigDecimal;

/** Steuern des Zeitraums in Cent (Lohnsteuer, Soli, Kirchensteuer). */
public final class TaxBreakdown {

    private final long incomeTaxCents;
    private final long solidaritySurchargeCents;
    private final long churchTaxCents;
    private final BigDecimal churchTaxRatePercent;
    private final Long churchTaxBaseCents;

    public TaxBreakdown(long incomeTaxCents, long solidaritySurchargeCents, long churchTaxCents,
                        BigDecimal churchTaxRatePercent, Long churchTaxBaseCents) {
        this.incomeTaxCents = incomeTaxCents;
        this.solidaritySurchargeCents = solidaritySurchargeCents;
        this.churchTaxCents = churchTaxCents;
        this.churchTaxRatePercent = churchTaxRatePercent;
        this.churchTaxBaseCents = churchTaxBaseCents;
    }

    public static TaxBreakdown none() {
        return new TaxBreakdown(0, 0, 0, null, 0L);
    }

    /** Lohnsteuer (PAP {@code LSTLZZ}). */
    public long incomeTaxCents() { return incomeTaxCents; }
    /** Solidaritätszuschlag (PAP {@code SOLZLZZ}). */
    public long solidaritySurchargeCents() { return solidaritySurchargeCents; }
    public long churchTaxCents() { return churchTaxCents; }
    /** Kirchensteuersatz bei Kirchenmitgliedschaft, sonst {@code null}. */
    public BigDecimal churchTaxRatePercent() { return churchTaxRatePercent; }
    /** Bemessungsgrundlage Kirchensteuer (PAP {@code BK}). */
    public Long churchTaxBaseCents() { return churchTaxBaseCents; }
    public long totalCents() { return incomeTaxCents + solidaritySurchargeCents + churchTaxCents; }

    @Override
    public String toString() {
        return "TaxBreakdown[LSt=" + incomeTaxCents + ", SolZ=" + solidaritySurchargeCents + ", KiSt=" + churchTaxCents
                + ", BK=" + churchTaxBaseCents + "]";
    }
}
