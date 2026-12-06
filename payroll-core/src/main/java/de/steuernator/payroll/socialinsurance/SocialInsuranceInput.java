package de.steuernator.payroll.socialinsurance;

import java.time.YearMonth;
import java.util.Objects;

import de.steuernator.payroll.HealthInsuranceInput;

/**
 * Eingabe der Sozialversicherungsberechnung für <b>einen Monat</b>.
 *
 * <p>Persönliche Merkmale sind bereits aufgelöst: {@code childlessSurcharge} (Kinderlosenzuschlag fällig),
 * {@code parent} (Elterneigenschaft, ggf. implizit), {@code eastLegalArea} (Rechtskreis Ost bis 2024).
 */
public final class SocialInsuranceInput {

    private final YearMonth month;
    private final long earningsCents;
    private final HealthInsuranceInput healthInsurance;
    private final boolean saxony;
    private final boolean childlessSurcharge;
    private final boolean parent;
    private final int childrenUnder25;
    private final boolean eastLegalArea;
    private final boolean pensionInsured;
    private final boolean unemploymentInsured;

    private SocialInsuranceInput(Builder b) {
        this.month = Objects.requireNonNull(b.month, "month");
        if (b.earningsCents < 0) {
            throw new IllegalArgumentException("earningsCents < 0");
        }
        this.earningsCents = b.earningsCents;
        this.healthInsurance = Objects.requireNonNull(b.healthInsurance, "healthInsurance");
        this.saxony = b.saxony;
        this.childlessSurcharge = b.childlessSurcharge;
        this.parent = b.parent;
        this.childrenUnder25 = b.childrenUnder25;
        this.eastLegalArea = b.eastLegalArea;
        this.pensionInsured = b.pensionInsured;
        this.unemploymentInsured = b.unemploymentInsured;
        if (childlessSurcharge && parent) {
            throw new IllegalArgumentException("Kinderlosenzuschlag und Elterneigenschaft schließen sich aus");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public YearMonth month() { return month; }
    /** Monatliches SV-pflichtiges Arbeitsentgelt AE (Brutto + geldwerter Vorteil) in Cent. */
    public long earningsCents() { return earningsCents; }
    public HealthInsuranceInput healthInsurance() { return healthInsurance; }
    public boolean saxony() { return saxony; }
    public boolean childlessSurcharge() { return childlessSurcharge; }
    public boolean parent() { return parent; }
    public int childrenUnder25() { return childrenUnder25; }
    public boolean eastLegalArea() { return eastLegalArea; }
    public boolean pensionInsured() { return pensionInsured; }
    public boolean unemploymentInsured() { return unemploymentInsured; }

    public Builder toBuilder() {
        return new Builder().month(month).earningsCents(earningsCents).healthInsurance(healthInsurance)
                .saxony(saxony).childlessSurcharge(childlessSurcharge).parent(parent).childrenUnder25(childrenUnder25)
                .eastLegalArea(eastLegalArea).pensionInsured(pensionInsured).unemploymentInsured(unemploymentInsured);
    }

    public static final class Builder {
        private YearMonth month;
        private long earningsCents;
        private HealthInsuranceInput healthInsurance;
        private boolean saxony;
        private boolean childlessSurcharge;
        private boolean parent;
        private int childrenUnder25;
        private boolean eastLegalArea;
        private boolean pensionInsured = true;
        private boolean unemploymentInsured = true;

        private Builder() {
        }

        public Builder month(YearMonth v) { this.month = v; return this; }
        public Builder earningsCents(long v) { this.earningsCents = v; return this; }
        public Builder healthInsurance(HealthInsuranceInput v) { this.healthInsurance = v; return this; }
        public Builder saxony(boolean v) { this.saxony = v; return this; }
        public Builder childlessSurcharge(boolean v) { this.childlessSurcharge = v; return this; }
        public Builder parent(boolean v) { this.parent = v; return this; }
        public Builder childrenUnder25(int v) { this.childrenUnder25 = v; return this; }
        public Builder eastLegalArea(boolean v) { this.eastLegalArea = v; return this; }
        public Builder pensionInsured(boolean v) { this.pensionInsured = v; return this; }
        public Builder unemploymentInsured(boolean v) { this.unemploymentInsured = v; return this; }

        public SocialInsuranceInput build() {
            return new SocialInsuranceInput(this);
        }
    }
}
