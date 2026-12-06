package de.steuernator.payroll;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Krankenversicherungsdaten der Eingabe.
 *
 * <ul>
 *   <li>{@code additionalContributionRatePercent}: kassenindividueller Zusatzbeitrag (voller Satz), {@code null} =
 *       durchschnittlicher Zusatzbeitrag des Jahres; bei {@link HealthInsuranceType#PRIVATE} ignoriert.</li>
 *   <li>{@code privateMonthlyPremiumCents}: PKV-Gesamtprämie inkl. Pflegepflichtversicherung pro Monat.</li>
 *   <li>{@code privateMonthlyCarePremiumCents}: davon PV-Anteil; Pflicht bei {@code employerSubsidy}.</li>
 * </ul>
 */
public final class HealthInsuranceInput {

    private final HealthInsuranceType type;
    private final BigDecimal additionalContributionRatePercent;
    private final Long privateMonthlyPremiumCents;
    private final Long privateMonthlyCarePremiumCents;
    private final boolean employerSubsidy;

    private HealthInsuranceInput(Builder b) {
        this.type = Objects.requireNonNull(b.type, "type");
        this.additionalContributionRatePercent = b.additionalContributionRatePercent;
        this.privateMonthlyPremiumCents = b.privateMonthlyPremiumCents;
        this.privateMonthlyCarePremiumCents = b.privateMonthlyCarePremiumCents;
        this.employerSubsidy = b.employerSubsidy;
    }

    public static Builder builder(HealthInsuranceType type) {
        return new Builder().type(type);
    }

    /** Gesetzlich pflichtversichert mit kassenindividuellem Zusatzbeitrag ({@code null} = Ø-ZB). */
    public static HealthInsuranceInput statutory(String additionalContributionRatePercent) {
        return builder(HealthInsuranceType.STATUTORY)
                .additionalContributionRatePercent(additionalContributionRatePercent == null ? null
                        : new BigDecimal(additionalContributionRatePercent))
                .build();
    }

    /** Privat versichert mit Gesamtprämie und PV-Anteil. */
    public static HealthInsuranceInput privateInsurance(long premiumCents, Long carePremiumCents, boolean employerSubsidy) {
        return builder(HealthInsuranceType.PRIVATE).privateMonthlyPremiumCents(premiumCents)
                .privateMonthlyCarePremiumCents(carePremiumCents).employerSubsidy(employerSubsidy).build();
    }

    public HealthInsuranceType type() { return type; }
    public BigDecimal additionalContributionRatePercent() { return additionalContributionRatePercent; }
    public Long privateMonthlyPremiumCents() { return privateMonthlyPremiumCents; }
    public Long privateMonthlyCarePremiumCents() { return privateMonthlyCarePremiumCents; }
    public boolean employerSubsidy() { return employerSubsidy; }

    public Builder toBuilder() {
        return new Builder().type(type).additionalContributionRatePercent(additionalContributionRatePercent)
                .privateMonthlyPremiumCents(privateMonthlyPremiumCents)
                .privateMonthlyCarePremiumCents(privateMonthlyCarePremiumCents).employerSubsidy(employerSubsidy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof HealthInsuranceInput)) {
            return false;
        }
        HealthInsuranceInput h = (HealthInsuranceInput) o;
        return employerSubsidy == h.employerSubsidy && type == h.type
                && Objects.equals(additionalContributionRatePercent, h.additionalContributionRatePercent)
                && Objects.equals(privateMonthlyPremiumCents, h.privateMonthlyPremiumCents)
                && Objects.equals(privateMonthlyCarePremiumCents, h.privateMonthlyCarePremiumCents);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, additionalContributionRatePercent, privateMonthlyPremiumCents,
                privateMonthlyCarePremiumCents, employerSubsidy);
    }

    @Override
    public String toString() {
        return "HealthInsuranceInput[" + type + ", ZB=" + additionalContributionRatePercent + ", premium="
                + privateMonthlyPremiumCents + ", care=" + privateMonthlyCarePremiumCents + ", subsidy="
                + employerSubsidy + "]";
    }

    public static final class Builder {
        private HealthInsuranceType type;
        private BigDecimal additionalContributionRatePercent;
        private Long privateMonthlyPremiumCents;
        private Long privateMonthlyCarePremiumCents;
        private boolean employerSubsidy = true;

        private Builder() {
        }

        public Builder type(HealthInsuranceType v) { this.type = v; return this; }
        public Builder additionalContributionRatePercent(BigDecimal v) { this.additionalContributionRatePercent = v; return this; }
        public Builder privateMonthlyPremiumCents(Long v) { this.privateMonthlyPremiumCents = v; return this; }
        public Builder privateMonthlyCarePremiumCents(Long v) { this.privateMonthlyCarePremiumCents = v; return this; }
        public Builder employerSubsidy(boolean v) { this.employerSubsidy = v; return this; }

        public HealthInsuranceInput build() {
            return new HealthInsuranceInput(this);
        }
    }
}
