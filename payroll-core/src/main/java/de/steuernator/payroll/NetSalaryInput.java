package de.steuernator.payroll;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Fachliche Eingabe einer Brutto-Netto-Berechnung (entspricht {@code NetSalaryRequest} der API).
 *
 * <p>Standardwerte wie in der Spec: Monat 12, kein geldwerter Vorteil, ZKF 0, keine Kinder, keine
 * Elterneigenschaft, keine Kirchensteuer, RV- und AV-pflichtig, kein Freibetrag. Fehlen Geburtsjahr und Alter,
 * gilt Alter 30 (ADR 0005 Nr. 9). Die fachliche Validierung erfolgt in {@link NetSalaryCalculator}.
 */
public final class NetSalaryInput {

    private final int year;
    private final int month;
    private final PayPeriod payPeriod;
    private final long grossCents;
    private final long companyCarBenefitMonthlyCents;
    private final int taxClass;
    private final BigDecimal factor;
    private final BigDecimal childAllowanceFactor;
    private final int childrenUnder25;
    private final boolean parent;
    private final Integer birthYear;
    private final Integer birthMonth;
    private final Integer age;
    private final PensionLegalArea pensionLegalArea;
    private final boolean churchMember;
    private final FederalState federalState;
    private final HealthInsuranceInput healthInsurance;
    private final boolean pensionInsured;
    private final boolean unemploymentInsured;
    private final long annualTaxAllowanceCents;

    private NetSalaryInput(Builder b) {
        this.year = b.year;
        this.month = b.month;
        this.payPeriod = Objects.requireNonNull(b.payPeriod, "payPeriod");
        this.grossCents = b.grossCents;
        this.companyCarBenefitMonthlyCents = b.companyCarBenefitMonthlyCents;
        this.taxClass = b.taxClass;
        this.factor = b.factor;
        this.childAllowanceFactor = b.childAllowanceFactor == null ? BigDecimal.ZERO : b.childAllowanceFactor;
        this.childrenUnder25 = b.childrenUnder25;
        this.parent = b.parent;
        this.birthYear = b.birthYear;
        this.birthMonth = b.birthMonth;
        this.age = b.age;
        this.pensionLegalArea = b.pensionLegalArea;
        this.churchMember = b.churchMember;
        this.federalState = Objects.requireNonNull(b.federalState, "federalState");
        this.healthInsurance = Objects.requireNonNull(b.healthInsurance, "healthInsurance");
        this.pensionInsured = b.pensionInsured;
        this.unemploymentInsured = b.unemploymentInsured;
        this.annualTaxAllowanceCents = b.annualTaxAllowanceCents;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int year() { return year; }
    public int month() { return month; }
    /** Abrechnungsmonat (bestimmt Rechtsstand und PAP-Version). */
    public YearMonth yearMonth() { return YearMonth.of(year, month); }
    public PayPeriod payPeriod() { return payPeriod; }
    /** Bruttoarbeitslohn im gewählten Zeitraum (ohne geldwerten Vorteil). */
    public long grossCents() { return grossCents; }
    public long companyCarBenefitMonthlyCents() { return companyCarBenefitMonthlyCents; }
    public int taxClass() { return taxClass; }
    /** Faktor (Faktorverfahren, nur Steuerklasse IV) oder {@code null}. */
    public BigDecimal factor() { return factor; }
    public BigDecimal childAllowanceFactor() { return childAllowanceFactor; }
    public int childrenUnder25() { return childrenUnder25; }
    /** Elterneigenschaft laut Eingabe (ohne implizite Ableitung). */
    public boolean parent() { return parent; }
    public Integer birthYear() { return birthYear; }
    public Integer birthMonth() { return birthMonth; }
    public Integer age() { return age; }
    public PensionLegalArea pensionLegalArea() { return pensionLegalArea; }
    public boolean churchMember() { return churchMember; }
    public FederalState federalState() { return federalState; }
    public HealthInsuranceInput healthInsurance() { return healthInsurance; }
    public boolean pensionInsured() { return pensionInsured; }
    public boolean unemploymentInsured() { return unemploymentInsured; }
    public long annualTaxAllowanceCents() { return annualTaxAllowanceCents; }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.year = year;
        b.month = month;
        b.payPeriod = payPeriod;
        b.grossCents = grossCents;
        b.companyCarBenefitMonthlyCents = companyCarBenefitMonthlyCents;
        b.taxClass = taxClass;
        b.factor = factor;
        b.childAllowanceFactor = childAllowanceFactor;
        b.childrenUnder25 = childrenUnder25;
        b.parent = parent;
        b.birthYear = birthYear;
        b.birthMonth = birthMonth;
        b.age = age;
        b.pensionLegalArea = pensionLegalArea;
        b.churchMember = churchMember;
        b.federalState = federalState;
        b.healthInsurance = healthInsurance;
        b.pensionInsured = pensionInsured;
        b.unemploymentInsured = unemploymentInsured;
        b.annualTaxAllowanceCents = annualTaxAllowanceCents;
        return b;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof NetSalaryInput)) {
            return false;
        }
        NetSalaryInput n = (NetSalaryInput) o;
        return year == n.year && month == n.month && grossCents == n.grossCents
                && companyCarBenefitMonthlyCents == n.companyCarBenefitMonthlyCents && taxClass == n.taxClass
                && childrenUnder25 == n.childrenUnder25 && parent == n.parent && churchMember == n.churchMember
                && pensionInsured == n.pensionInsured && unemploymentInsured == n.unemploymentInsured
                && annualTaxAllowanceCents == n.annualTaxAllowanceCents && payPeriod == n.payPeriod
                && Objects.equals(factor, n.factor) && childAllowanceFactor.compareTo(n.childAllowanceFactor) == 0
                && Objects.equals(birthYear, n.birthYear) && Objects.equals(birthMonth, n.birthMonth)
                && Objects.equals(age, n.age) && pensionLegalArea == n.pensionLegalArea
                && federalState == n.federalState && healthInsurance.equals(n.healthInsurance);
    }

    @Override
    public int hashCode() {
        return Objects.hash(year, month, payPeriod, grossCents, taxClass, federalState, healthInsurance);
    }

    /** Bewusst ohne Gehaltswerte (NFA-07: keine personenbezogenen Eingaben in Logs). */
    @Override
    public String toString() {
        return "NetSalaryInput[" + year + "-" + month + ", " + payPeriod + ", StKl " + taxClass + ", "
                + federalState + ", " + healthInsurance.type() + "]";
    }

    public static final class Builder {
        private int year;
        private int month = 12;
        private PayPeriod payPeriod = PayPeriod.MONTHLY;
        private long grossCents;
        private long companyCarBenefitMonthlyCents;
        private int taxClass = 1;
        private BigDecimal factor;
        private BigDecimal childAllowanceFactor = BigDecimal.ZERO;
        private int childrenUnder25;
        private boolean parent;
        private Integer birthYear;
        private Integer birthMonth;
        private Integer age;
        private PensionLegalArea pensionLegalArea;
        private boolean churchMember;
        private FederalState federalState;
        private HealthInsuranceInput healthInsurance;
        private boolean pensionInsured = true;
        private boolean unemploymentInsured = true;
        private long annualTaxAllowanceCents;

        private Builder() {
        }

        public Builder year(int v) { this.year = v; return this; }
        public Builder month(int v) { this.month = v; return this; }
        public Builder yearMonth(YearMonth v) { this.year = v.getYear(); this.month = v.getMonthValue(); return this; }
        public Builder payPeriod(PayPeriod v) { this.payPeriod = v; return this; }
        public Builder grossCents(long v) { this.grossCents = v; return this; }
        public Builder companyCarBenefitMonthlyCents(long v) { this.companyCarBenefitMonthlyCents = v; return this; }
        public Builder taxClass(int v) { this.taxClass = v; return this; }
        public Builder factor(BigDecimal v) { this.factor = v; return this; }
        public Builder childAllowanceFactor(BigDecimal v) { this.childAllowanceFactor = v; return this; }
        public Builder childrenUnder25(int v) { this.childrenUnder25 = v; return this; }
        public Builder parent(boolean v) { this.parent = v; return this; }
        public Builder birthYear(Integer v) { this.birthYear = v; return this; }
        public Builder birthMonth(Integer v) { this.birthMonth = v; return this; }
        public Builder age(Integer v) { this.age = v; return this; }
        public Builder pensionLegalArea(PensionLegalArea v) { this.pensionLegalArea = v; return this; }
        public Builder churchMember(boolean v) { this.churchMember = v; return this; }
        public Builder federalState(FederalState v) { this.federalState = v; return this; }
        public Builder healthInsurance(HealthInsuranceInput v) { this.healthInsurance = v; return this; }
        public Builder pensionInsured(boolean v) { this.pensionInsured = v; return this; }
        public Builder unemploymentInsured(boolean v) { this.unemploymentInsured = v; return this; }
        public Builder annualTaxAllowanceCents(long v) { this.annualTaxAllowanceCents = v; return this; }

        public NetSalaryInput build() {
            return new NetSalaryInput(this);
        }
    }
}
