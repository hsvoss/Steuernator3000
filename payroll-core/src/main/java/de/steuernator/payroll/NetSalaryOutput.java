package de.steuernator.payroll;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import de.steuernator.payroll.socialinsurance.SocialInsuranceResult;

/**
 * Ergebnis einer Brutto-Netto-Berechnung (entspricht {@code NetSalaryResult} der API). Alle Beträge in Cent im
 * gewählten Zeitraum ({@link #payPeriod()}).
 *
 * <p>Formeln (ADR 0005 Nr. 7): {@code net = taxableGross − taxes.total − socialInsurance.total}
 * (bei PKV inkl. Eigenanteil der Prämie), {@code payout = net − geldwerter Vorteil}.
 */
public final class NetSalaryOutput {

    private final int year;
    private final int month;
    private final PayPeriod payPeriod;
    private final long grossCents;
    private final long taxableGrossCents;
    private final long companyCarBenefitCents;
    private final TaxBreakdown taxes;
    private final SocialInsuranceResult socialInsurance;
    private final String papVersion;
    private final List<Notice> notices;

    private NetSalaryOutput(Builder b) {
        this.year = b.year;
        this.month = b.month;
        this.payPeriod = Objects.requireNonNull(b.payPeriod, "payPeriod");
        this.grossCents = b.grossCents;
        this.taxableGrossCents = b.taxableGrossCents;
        this.companyCarBenefitCents = b.companyCarBenefitCents;
        this.taxes = Objects.requireNonNull(b.taxes, "taxes");
        this.socialInsurance = Objects.requireNonNull(b.socialInsurance, "socialInsurance");
        this.papVersion = Objects.requireNonNull(b.papVersion, "papVersion");
        this.notices = Collections.unmodifiableList(new ArrayList<>(b.notices));
    }

    public static Builder builder() {
        return new Builder();
    }

    public int year() { return year; }
    public int month() { return month; }
    public PayPeriod payPeriod() { return payPeriod; }
    /** Bruttoarbeitslohn in Geld (ohne geldwerten Vorteil). */
    public long grossCents() { return grossCents; }
    /** Steuer-/SV-Brutto = Brutto + geldwerter Vorteil des Zeitraums. */
    public long taxableGrossCents() { return taxableGrossCents; }
    /** Geldwerter Vorteil des Zeitraums. */
    public long companyCarBenefitCents() { return companyCarBenefitCents; }
    public TaxBreakdown taxes() { return taxes; }
    /** Sozialversicherung (AN und AG) des Zeitraums. */
    public SocialInsuranceResult socialInsurance() { return socialInsurance; }
    public EmploymentType employmentType() { return socialInsurance.employmentType(); }
    /** Verwendete PAP-Version (Registry-Name, z. B. {@code Lohnsteuer2026}). */
    public String papVersion() { return papVersion; }
    public List<Notice> notices() { return notices; }

    /** AN-Sozialabgaben inkl. PKV-Eigenanteil. */
    public long socialInsuranceTotalCents() { return socialInsurance.employeeTotalCents(); }
    public long netCents() { return taxableGrossCents - taxes.totalCents() - socialInsurance.employeeTotalCents(); }
    public long payoutCents() { return netCents() - companyCarBenefitCents; }
    /** Arbeitgeberanteile KV/PV/RV/AV (bei PKV: Zuschüsse), ohne Umlagen. */
    public long employerSocialInsuranceCents() { return socialInsurance.employerSocialInsuranceCents(); }
    /** Arbeitgeberkosten = Steuer-/SV-Brutto + AG-Anteile + ggf. Pauschsteuer (Minijob). */
    public long employerTotalCostCents() {
        Long flat = socialInsurance.employerFlatRateTaxCents();
        return taxableGrossCents + employerSocialInsuranceCents() + (flat == null ? 0L : flat);
    }

    public boolean hasNotice(String code) {
        for (Notice n : notices) {
            if (n.code().equals(code)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return "NetSalaryOutput[" + year + "-" + month + " " + payPeriod + ", " + papVersion + ", net=" + netCents()
                + ", payout=" + payoutCents() + ", " + taxes + ", " + socialInsurance + ", notices=" + notices + "]";
    }

    public static final class Builder {
        private int year;
        private int month;
        private PayPeriod payPeriod;
        private long grossCents;
        private long taxableGrossCents;
        private long companyCarBenefitCents;
        private TaxBreakdown taxes;
        private SocialInsuranceResult socialInsurance;
        private String papVersion;
        private final List<Notice> notices = new ArrayList<>();

        private Builder() {
        }

        public Builder year(int v) { this.year = v; return this; }
        public Builder month(int v) { this.month = v; return this; }
        public Builder payPeriod(PayPeriod v) { this.payPeriod = v; return this; }
        public Builder grossCents(long v) { this.grossCents = v; return this; }
        public Builder taxableGrossCents(long v) { this.taxableGrossCents = v; return this; }
        public Builder companyCarBenefitCents(long v) { this.companyCarBenefitCents = v; return this; }
        public Builder taxes(TaxBreakdown v) { this.taxes = v; return this; }
        public Builder socialInsurance(SocialInsuranceResult v) { this.socialInsurance = v; return this; }
        public Builder papVersion(String v) { this.papVersion = v; return this; }
        public Builder notice(Notice v) { this.notices.add(v); return this; }
        public Builder notices(List<Notice> v) { this.notices.addAll(v); return this; }

        public NetSalaryOutput build() {
            return new NetSalaryOutput(this);
        }
    }
}
