package de.steuernator.payroll.socialinsurance;

import java.math.BigDecimal;
import java.util.Objects;

import de.steuernator.payroll.EmploymentType;

/**
 * Ergebnis der Sozialversicherungsberechnung: Arbeitnehmer- und Arbeitgeberanteile je Versicherungszweig
 * (Cent), angewandte AN-Sätze und Bemessungsgrundlagen.
 *
 * <p>Bei PKV sind KV/PV-Beiträge 0; der AN-Eigenanteil an der Prämie steht in {@link #employeePrivatePremiumCents()},
 * die Arbeitgeberzuschüsse in {@link #employerSubsidyHealthCents()}/{@link #employerSubsidyCareCents()} und
 * zusätzlich in {@link #employerHealthCents()}/{@link #employerCareCents()} (Arbeitgeberkosten KV/PV).
 * Optionale Felder sind {@code null}, wenn sie für die Konstellation keine Bedeutung haben.
 */
public final class SocialInsuranceResult {

    private final EmploymentType employmentType;
    private final long earningsCents;

    private final long employeeHealthCents;
    private final long employeeCareCents;
    private final long employeePensionCents;
    private final long employeeUnemploymentCents;
    private final Long employeePrivatePremiumCents;

    private final long employerHealthCents;
    private final long employerCareCents;
    private final long employerPensionCents;
    private final long employerUnemploymentCents;
    private final Long employerSubsidyHealthCents;
    private final Long employerSubsidyCareCents;
    private final Long employerFlatRateTaxCents;

    private final BigDecimal healthEmployeeRatePercent;
    private final BigDecimal careEmployeeRatePercent;
    private final BigDecimal pensionEmployeeRatePercent;
    private final BigDecimal unemploymentEmployeeRatePercent;
    private final BigDecimal additionalContributionRatePercent;

    private final long healthCareAssessmentBaseCents;
    private final long pensionUnemploymentAssessmentBaseCents;
    private final Long employeeAssessmentBaseCents;

    private SocialInsuranceResult(Builder b) {
        this.employmentType = Objects.requireNonNull(b.employmentType, "employmentType");
        this.earningsCents = b.earningsCents;
        this.employeeHealthCents = b.employeeHealthCents;
        this.employeeCareCents = b.employeeCareCents;
        this.employeePensionCents = b.employeePensionCents;
        this.employeeUnemploymentCents = b.employeeUnemploymentCents;
        this.employeePrivatePremiumCents = b.employeePrivatePremiumCents;
        this.employerHealthCents = b.employerHealthCents;
        this.employerCareCents = b.employerCareCents;
        this.employerPensionCents = b.employerPensionCents;
        this.employerUnemploymentCents = b.employerUnemploymentCents;
        this.employerSubsidyHealthCents = b.employerSubsidyHealthCents;
        this.employerSubsidyCareCents = b.employerSubsidyCareCents;
        this.employerFlatRateTaxCents = b.employerFlatRateTaxCents;
        this.healthEmployeeRatePercent = b.healthEmployeeRatePercent;
        this.careEmployeeRatePercent = b.careEmployeeRatePercent;
        this.pensionEmployeeRatePercent = b.pensionEmployeeRatePercent;
        this.unemploymentEmployeeRatePercent = b.unemploymentEmployeeRatePercent;
        this.additionalContributionRatePercent = b.additionalContributionRatePercent;
        this.healthCareAssessmentBaseCents = b.healthCareAssessmentBaseCents;
        this.pensionUnemploymentAssessmentBaseCents = b.pensionUnemploymentAssessmentBaseCents;
        this.employeeAssessmentBaseCents = b.employeeAssessmentBaseCents;
    }

    public static Builder builder(EmploymentType type) {
        return new Builder().employmentType(type);
    }

    public EmploymentType employmentType() { return employmentType; }
    /** Arbeitsentgelt AE (Monat bzw. × 12 nach {@link #scaled(int)}). */
    public long earningsCents() { return earningsCents; }

    public long employeeHealthCents() { return employeeHealthCents; }
    public long employeeCareCents() { return employeeCareCents; }
    public long employeePensionCents() { return employeePensionCents; }
    public long employeeUnemploymentCents() { return employeeUnemploymentCents; }
    /** PKV: Prämie − Arbeitgeberzuschuss; sonst {@code null}. */
    public Long employeePrivatePremiumCents() { return employeePrivatePremiumCents; }

    /** Summe der AN-Abzüge inkl. PKV-Eigenanteil. */
    public long employeeTotalCents() {
        return employeeHealthCents + employeeCareCents + employeePensionCents + employeeUnemploymentCents
                + (employeePrivatePremiumCents == null ? 0L : employeePrivatePremiumCents);
    }

    /** GKV: AG-Anteil KV; Minijob: KV-Pauschale; PKV: Zuschuss KV. */
    public long employerHealthCents() { return employerHealthCents; }
    /** GKV: AG-Anteil PV; PKV: Zuschuss PV. */
    public long employerCareCents() { return employerCareCents; }
    /** AG-Anteil RV bzw. Minijob-Pauschale RV. */
    public long employerPensionCents() { return employerPensionCents; }
    public long employerUnemploymentCents() { return employerUnemploymentCents; }
    public Long employerSubsidyHealthCents() { return employerSubsidyHealthCents; }
    public Long employerSubsidyCareCents() { return employerSubsidyCareCents; }
    /** Pauschsteuer des Arbeitgebers (Minijob), sonst {@code null}. */
    public Long employerFlatRateTaxCents() { return employerFlatRateTaxCents; }

    /** AG-Anteile KV+PV+RV+AV (bei PKV inkl. Zuschüsse, ohne Pauschsteuer, ohne Umlagen). */
    public long employerSocialInsuranceCents() {
        return employerHealthCents + employerCareCents + employerPensionCents + employerUnemploymentCents;
    }

    public BigDecimal healthEmployeeRatePercent() { return healthEmployeeRatePercent; }
    public BigDecimal careEmployeeRatePercent() { return careEmployeeRatePercent; }
    public BigDecimal pensionEmployeeRatePercent() { return pensionEmployeeRatePercent; }
    public BigDecimal unemploymentEmployeeRatePercent() { return unemploymentEmployeeRatePercent; }
    /** Angewandter (voller) Zusatzbeitragssatz KV bei GKV; {@code null} bei PKV. */
    public BigDecimal additionalContributionRatePercent() { return additionalContributionRatePercent; }

    /** Beitragspflichtige Einnahme KV/PV (nach BBG bzw. BE Gesamtbeitrag im Übergangsbereich). */
    public long healthCareAssessmentBaseCents() { return healthCareAssessmentBaseCents; }
    /** Beitragspflichtige Einnahme RV/AV (nach BBG bzw. BE Gesamtbeitrag im Übergangsbereich, Minijob: max(AE, 175 €)). */
    public long pensionUnemploymentAssessmentBaseCents() { return pensionUnemploymentAssessmentBaseCents; }
    /** Übergangsbereich Fassung B: BE für den AN-Anteil (§ 20 Abs. 2a Satz 6 SGB IV), sonst {@code null}. */
    public Long employeeAssessmentBaseCents() { return employeeAssessmentBaseCents; }

    /** Alle Beträge × {@code factor} (Jahresbetrachtung ADR 0005 Nr. 5: Monat × 12). Sätze unverändert. */
    public SocialInsuranceResult scaled(int factor) {
        if (factor == 1) {
            return this;
        }
        Builder b = toBuilder();
        b.earningsCents = earningsCents * factor;
        b.employeeHealthCents = employeeHealthCents * factor;
        b.employeeCareCents = employeeCareCents * factor;
        b.employeePensionCents = employeePensionCents * factor;
        b.employeeUnemploymentCents = employeeUnemploymentCents * factor;
        b.employeePrivatePremiumCents = mul(employeePrivatePremiumCents, factor);
        b.employerHealthCents = employerHealthCents * factor;
        b.employerCareCents = employerCareCents * factor;
        b.employerPensionCents = employerPensionCents * factor;
        b.employerUnemploymentCents = employerUnemploymentCents * factor;
        b.employerSubsidyHealthCents = mul(employerSubsidyHealthCents, factor);
        b.employerSubsidyCareCents = mul(employerSubsidyCareCents, factor);
        b.employerFlatRateTaxCents = mul(employerFlatRateTaxCents, factor);
        b.healthCareAssessmentBaseCents = healthCareAssessmentBaseCents * factor;
        b.pensionUnemploymentAssessmentBaseCents = pensionUnemploymentAssessmentBaseCents * factor;
        b.employeeAssessmentBaseCents = mul(employeeAssessmentBaseCents, factor);
        return b.build();
    }

    private static Long mul(Long v, int factor) {
        return v == null ? null : v * factor;
    }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.employmentType = employmentType;
        b.earningsCents = earningsCents;
        b.employeeHealthCents = employeeHealthCents;
        b.employeeCareCents = employeeCareCents;
        b.employeePensionCents = employeePensionCents;
        b.employeeUnemploymentCents = employeeUnemploymentCents;
        b.employeePrivatePremiumCents = employeePrivatePremiumCents;
        b.employerHealthCents = employerHealthCents;
        b.employerCareCents = employerCareCents;
        b.employerPensionCents = employerPensionCents;
        b.employerUnemploymentCents = employerUnemploymentCents;
        b.employerSubsidyHealthCents = employerSubsidyHealthCents;
        b.employerSubsidyCareCents = employerSubsidyCareCents;
        b.employerFlatRateTaxCents = employerFlatRateTaxCents;
        b.healthEmployeeRatePercent = healthEmployeeRatePercent;
        b.careEmployeeRatePercent = careEmployeeRatePercent;
        b.pensionEmployeeRatePercent = pensionEmployeeRatePercent;
        b.unemploymentEmployeeRatePercent = unemploymentEmployeeRatePercent;
        b.additionalContributionRatePercent = additionalContributionRatePercent;
        b.healthCareAssessmentBaseCents = healthCareAssessmentBaseCents;
        b.pensionUnemploymentAssessmentBaseCents = pensionUnemploymentAssessmentBaseCents;
        b.employeeAssessmentBaseCents = employeeAssessmentBaseCents;
        return b;
    }

    @Override
    public String toString() {
        return "SocialInsuranceResult[" + employmentType + ", AN KV/PV/RV/AV=" + employeeHealthCents + "/"
                + employeeCareCents + "/" + employeePensionCents + "/" + employeeUnemploymentCents
                + (employeePrivatePremiumCents == null ? "" : ", PKV-Eigenanteil=" + employeePrivatePremiumCents)
                + ", AG KV/PV/RV/AV=" + employerHealthCents + "/" + employerCareCents + "/" + employerPensionCents
                + "/" + employerUnemploymentCents
                + (employerFlatRateTaxCents == null ? "" : ", Pauschsteuer=" + employerFlatRateTaxCents) + "]";
    }

    /** Builder (nur innerhalb von payroll-core und in Tests gedacht). */
    public static final class Builder {
        private EmploymentType employmentType;
        private long earningsCents;
        private long employeeHealthCents;
        private long employeeCareCents;
        private long employeePensionCents;
        private long employeeUnemploymentCents;
        private Long employeePrivatePremiumCents;
        private long employerHealthCents;
        private long employerCareCents;
        private long employerPensionCents;
        private long employerUnemploymentCents;
        private Long employerSubsidyHealthCents;
        private Long employerSubsidyCareCents;
        private Long employerFlatRateTaxCents;
        private BigDecimal healthEmployeeRatePercent;
        private BigDecimal careEmployeeRatePercent;
        private BigDecimal pensionEmployeeRatePercent;
        private BigDecimal unemploymentEmployeeRatePercent;
        private BigDecimal additionalContributionRatePercent;
        private long healthCareAssessmentBaseCents;
        private long pensionUnemploymentAssessmentBaseCents;
        private Long employeeAssessmentBaseCents;

        private Builder() {
        }

        public Builder employmentType(EmploymentType v) { this.employmentType = v; return this; }
        public Builder earningsCents(long v) { this.earningsCents = v; return this; }
        public Builder employeeHealthCents(long v) { this.employeeHealthCents = v; return this; }
        public Builder employeeCareCents(long v) { this.employeeCareCents = v; return this; }
        public Builder employeePensionCents(long v) { this.employeePensionCents = v; return this; }
        public Builder employeeUnemploymentCents(long v) { this.employeeUnemploymentCents = v; return this; }
        public Builder employeePrivatePremiumCents(Long v) { this.employeePrivatePremiumCents = v; return this; }
        public Builder employerHealthCents(long v) { this.employerHealthCents = v; return this; }
        public Builder employerCareCents(long v) { this.employerCareCents = v; return this; }
        public Builder employerPensionCents(long v) { this.employerPensionCents = v; return this; }
        public Builder employerUnemploymentCents(long v) { this.employerUnemploymentCents = v; return this; }
        public Builder employerSubsidyHealthCents(Long v) { this.employerSubsidyHealthCents = v; return this; }
        public Builder employerSubsidyCareCents(Long v) { this.employerSubsidyCareCents = v; return this; }
        public Builder employerFlatRateTaxCents(Long v) { this.employerFlatRateTaxCents = v; return this; }
        public Builder healthEmployeeRatePercent(BigDecimal v) { this.healthEmployeeRatePercent = v; return this; }
        public Builder careEmployeeRatePercent(BigDecimal v) { this.careEmployeeRatePercent = v; return this; }
        public Builder pensionEmployeeRatePercent(BigDecimal v) { this.pensionEmployeeRatePercent = v; return this; }
        public Builder unemploymentEmployeeRatePercent(BigDecimal v) { this.unemploymentEmployeeRatePercent = v; return this; }
        public Builder additionalContributionRatePercent(BigDecimal v) { this.additionalContributionRatePercent = v; return this; }
        public Builder healthCareAssessmentBaseCents(long v) { this.healthCareAssessmentBaseCents = v; return this; }
        public Builder pensionUnemploymentAssessmentBaseCents(long v) { this.pensionUnemploymentAssessmentBaseCents = v; return this; }
        public Builder employeeAssessmentBaseCents(Long v) { this.employeeAssessmentBaseCents = v; return this; }

        public SocialInsuranceResult build() {
            return new SocialInsuranceResult(this);
        }
    }
}
