package de.steuernator.payroll;

import java.math.BigDecimal;

/** Bundesland (ISO 3166-2:DE ohne Präfix) mit den daraus abgeleiteten Merkmalen. */
public enum FederalState {
    BW, BY, BE, BB, HB, HH, HE, MV, NI, NW, RP, SL, SN, ST, SH, TH;

    private static final BigDecimal CHURCH_TAX_8 = new BigDecimal("8");
    private static final BigDecimal CHURCH_TAX_9 = new BigDecimal("9");

    /** Kirchensteuersatz in Prozent: 8 % in Bayern und Baden-Württemberg, sonst 9 %. */
    public BigDecimal churchTaxRatePercent() {
        return this == BY || this == BW ? CHURCH_TAX_8 : CHURCH_TAX_9;
    }

    /** Besonderheit Pflegeversicherung Sachsen (§ 58 Abs. 3 SGB XI, PAP {@code PVS}). */
    public boolean isSaxony() {
        return this == SN;
    }

    /**
     * Standard-Rechtskreis RV/AV bis 2024: Ost für BB, MV, SN, ST, TH; West sonst. Berlin ist nicht eindeutig
     * (Ost-/West-Berlin) und wird als West angenommen (ADR 0005 Nr. 6, Hinweis {@code LEGAL_AREA_ASSUMED}).
     */
    public PensionLegalArea defaultLegalArea() {
        switch (this) {
            case BB:
            case MV:
            case SN:
            case ST:
            case TH:
                return PensionLegalArea.EAST;
            default:
                return PensionLegalArea.WEST;
        }
    }

    /** {@code true}, wenn der Rechtskreis aus dem Bundesland nicht eindeutig folgt (Berlin). */
    public boolean legalAreaAmbiguous() {
        return this == BE;
    }
}
