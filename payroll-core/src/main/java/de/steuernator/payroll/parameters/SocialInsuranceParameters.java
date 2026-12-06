package de.steuernator.payroll.parameters;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Unveränderliches Wertobjekt mit allen Rechengrößen der Sozialversicherung für einen Gültigkeitszeitraum
 * (Monate {@code validFrom} bis {@code validTo}, beide inklusive).
 *
 * <p>Fachliche Grundlage: {@code docs/domain/sozialversicherung-rechengroessen.md}. Beitragssätze in Prozent
 * ({@code 14.6} = 14,6 %), Beträge in Cent. Feldnamen entsprechen – soweit vorhanden – den Eigenschaften von
 * {@code YearParameters} in {@code api/openapi.yaml}; {@link #provisionalFields()} verwendet dieselben Namen.
 */
public final class SocialInsuranceParameters {

    // Feldnamen für provisionalFields (identisch mit den API-Eigenschaften, wo vorhanden)
    public static final String HEALTH_AVERAGE_ADDITIONAL_RATE = "healthAverageAdditionalRatePercent";
    public static final String CARE_CHILDLESS_SURCHARGE = "careChildlessSurchargePercent";
    public static final String PENSION_RATE = "pensionRatePercent";
    public static final String TRANSITION_FACTOR_F = "transitionFactorF";
    public static final String MINIJOB_FLAT_RATE_TAX = "minijobFlatRateTaxPercent";
    public static final String MINIJOB_LIMIT = "minijobLimitMonthlyCents";

    private final String id;
    private final YearMonth validFrom;
    private final YearMonth validTo;

    // Krankenversicherung
    private final BigDecimal healthGeneralRatePercent;
    private final BigDecimal healthReducedRatePercent;
    private final BigDecimal healthAverageAdditionalRatePercent;
    private final long contributionCeilingHealthCareMonthlyCents;
    private final long compulsoryInsuranceLimitYearlyCents;

    // Pflegeversicherung
    private final BigDecimal careRatePercent;
    private final BigDecimal careEmployeeRatePercent;
    private final BigDecimal careEmployerRatePercent;
    private final BigDecimal careEmployeeRateSaxonyPercent;
    private final BigDecimal careEmployerRateSaxonyPercent;
    private final BigDecimal careChildlessSurchargePercent;
    private final BigDecimal careChildDiscountPercent;

    // Renten- und Arbeitslosenversicherung
    private final BigDecimal pensionRatePercent;
    private final BigDecimal unemploymentRatePercent;
    private final long contributionCeilingPensionMonthlyCents;
    private final Long contributionCeilingPensionEastMonthlyCents;

    // Minijob und Übergangsbereich
    private final long minijobLimitMonthlyCents;
    private final long transitionZoneUpperLimitMonthlyCents;
    private final BigDecimal transitionFactorF;
    private final TransitionFormula transitionFormula;
    private final BigDecimal minijobFlatRateHealthPercent;
    private final BigDecimal minijobFlatRatePensionPercent;
    private final BigDecimal minijobFlatRateTaxPercent;
    private final long minijobMinimumPensionBaseCents;

    private final Set<String> provisionalFields;
    private final List<String> sources;

    private SocialInsuranceParameters(Builder b) {
        this.id = req(b.id, "id");
        this.validFrom = req(b.validFrom, "validFrom");
        this.validTo = req(b.validTo, "validTo");
        if (validTo.isBefore(validFrom)) {
            throw new IllegalArgumentException(id + ": validTo vor validFrom");
        }
        this.healthGeneralRatePercent = req(b.healthGeneralRatePercent, "healthGeneralRatePercent");
        this.healthReducedRatePercent = req(b.healthReducedRatePercent, "healthReducedRatePercent");
        this.healthAverageAdditionalRatePercent = req(b.healthAverageAdditionalRatePercent,
                "healthAverageAdditionalRatePercent");
        this.contributionCeilingHealthCareMonthlyCents = positive(b.contributionCeilingHealthCareMonthlyCents,
                "contributionCeilingHealthCareMonthlyCents");
        this.compulsoryInsuranceLimitYearlyCents = positive(b.compulsoryInsuranceLimitYearlyCents,
                "compulsoryInsuranceLimitYearlyCents");
        this.careRatePercent = req(b.careRatePercent, "careRatePercent");
        this.careEmployeeRatePercent = req(b.careEmployeeRatePercent, "careEmployeeRatePercent");
        this.careEmployerRatePercent = req(b.careEmployerRatePercent, "careEmployerRatePercent");
        this.careEmployeeRateSaxonyPercent = req(b.careEmployeeRateSaxonyPercent, "careEmployeeRateSaxonyPercent");
        this.careEmployerRateSaxonyPercent = req(b.careEmployerRateSaxonyPercent, "careEmployerRateSaxonyPercent");
        this.careChildlessSurchargePercent = req(b.careChildlessSurchargePercent, "careChildlessSurchargePercent");
        this.careChildDiscountPercent = b.careChildDiscountPercent;
        this.pensionRatePercent = req(b.pensionRatePercent, "pensionRatePercent");
        this.unemploymentRatePercent = req(b.unemploymentRatePercent, "unemploymentRatePercent");
        this.contributionCeilingPensionMonthlyCents = positive(b.contributionCeilingPensionMonthlyCents,
                "contributionCeilingPensionMonthlyCents");
        this.contributionCeilingPensionEastMonthlyCents = b.contributionCeilingPensionEastMonthlyCents;
        this.minijobLimitMonthlyCents = positive(b.minijobLimitMonthlyCents, "minijobLimitMonthlyCents");
        this.transitionZoneUpperLimitMonthlyCents = positive(b.transitionZoneUpperLimitMonthlyCents,
                "transitionZoneUpperLimitMonthlyCents");
        if (transitionZoneUpperLimitMonthlyCents <= minijobLimitMonthlyCents) {
            throw new IllegalArgumentException(id + ": Obergrenze Übergangsbereich muss über der Minijobgrenze liegen");
        }
        this.transitionFactorF = req(b.transitionFactorF, "transitionFactorF");
        this.transitionFormula = req(b.transitionFormula, "transitionFormula");
        this.minijobFlatRateHealthPercent = req(b.minijobFlatRateHealthPercent, "minijobFlatRateHealthPercent");
        this.minijobFlatRatePensionPercent = req(b.minijobFlatRatePensionPercent, "minijobFlatRatePensionPercent");
        this.minijobFlatRateTaxPercent = req(b.minijobFlatRateTaxPercent, "minijobFlatRateTaxPercent");
        this.minijobMinimumPensionBaseCents = positive(b.minijobMinimumPensionBaseCents,
                "minijobMinimumPensionBaseCents");
        this.provisionalFields = Collections.unmodifiableSet(new LinkedHashSet<>(b.provisionalFields));
        this.sources = Collections.unmodifiableList(new ArrayList<>(b.sources));
        if (sources.isEmpty()) {
            throw new IllegalArgumentException(id + ": mindestens eine Quelle erforderlich");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Kopie als Builder (z. B. für unterjährige Änderungen). */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.id = id;
        b.validFrom = validFrom;
        b.validTo = validTo;
        b.healthGeneralRatePercent = healthGeneralRatePercent;
        b.healthReducedRatePercent = healthReducedRatePercent;
        b.healthAverageAdditionalRatePercent = healthAverageAdditionalRatePercent;
        b.contributionCeilingHealthCareMonthlyCents = contributionCeilingHealthCareMonthlyCents;
        b.compulsoryInsuranceLimitYearlyCents = compulsoryInsuranceLimitYearlyCents;
        b.careRatePercent = careRatePercent;
        b.careEmployeeRatePercent = careEmployeeRatePercent;
        b.careEmployerRatePercent = careEmployerRatePercent;
        b.careEmployeeRateSaxonyPercent = careEmployeeRateSaxonyPercent;
        b.careEmployerRateSaxonyPercent = careEmployerRateSaxonyPercent;
        b.careChildlessSurchargePercent = careChildlessSurchargePercent;
        b.careChildDiscountPercent = careChildDiscountPercent;
        b.pensionRatePercent = pensionRatePercent;
        b.unemploymentRatePercent = unemploymentRatePercent;
        b.contributionCeilingPensionMonthlyCents = contributionCeilingPensionMonthlyCents;
        b.contributionCeilingPensionEastMonthlyCents = contributionCeilingPensionEastMonthlyCents;
        b.minijobLimitMonthlyCents = minijobLimitMonthlyCents;
        b.transitionZoneUpperLimitMonthlyCents = transitionZoneUpperLimitMonthlyCents;
        b.transitionFactorF = transitionFactorF;
        b.transitionFormula = transitionFormula;
        b.minijobFlatRateHealthPercent = minijobFlatRateHealthPercent;
        b.minijobFlatRatePensionPercent = minijobFlatRatePensionPercent;
        b.minijobFlatRateTaxPercent = minijobFlatRateTaxPercent;
        b.minijobMinimumPensionBaseCents = minijobMinimumPensionBaseCents;
        b.provisionalFields.addAll(provisionalFields);
        b.sources.addAll(sources);
        return b;
    }

    /** Kennung des Parametersatzes, z. B. {@code P2022b}. */
    public String id() { return id; }
    public YearMonth validFrom() { return validFrom; }
    public YearMonth validTo() { return validTo; }

    public boolean covers(YearMonth month) {
        return !month.isBefore(validFrom) && !month.isAfter(validTo);
    }

    /** Allgemeiner Beitragssatz KV (§ 241 SGB V). */
    public BigDecimal healthGeneralRatePercent() { return healthGeneralRatePercent; }
    /** Ermäßigter Beitragssatz KV (§ 243 SGB V) – in v1 nur als Rechengröße ausgewiesen. */
    public BigDecimal healthReducedRatePercent() { return healthReducedRatePercent; }
    /** Durchschnittlicher Zusatzbeitragssatz (§ 242a SGB V). */
    public BigDecimal healthAverageAdditionalRatePercent() { return healthAverageAdditionalRatePercent; }
    /** Beitragsbemessungsgrenze KV/PV pro Monat. */
    public long contributionCeilingHealthCareMonthlyCents() { return contributionCeilingHealthCareMonthlyCents; }
    /** Jahresarbeitsentgeltgrenze (Versicherungspflichtgrenze) – nur für Hinweise. */
    public long compulsoryInsuranceLimitYearlyCents() { return compulsoryInsuranceLimitYearlyCents; }

    /** Beitragssatz soziale Pflegeversicherung gesamt (ohne Kinderlosenzuschlag). */
    public BigDecimal careRatePercent() { return careRatePercent; }
    /** AN-Anteil PV ohne Zuschlag/Abschlag (außerhalb Sachsens). */
    public BigDecimal careEmployeeRatePercent() { return careEmployeeRatePercent; }
    /** AG-Anteil PV (außerhalb Sachsens). */
    public BigDecimal careEmployerRatePercent() { return careEmployerRatePercent; }
    /** AN-Anteil PV in Sachsen (§ 58 Abs. 3 SGB XI). */
    public BigDecimal careEmployeeRateSaxonyPercent() { return careEmployeeRateSaxonyPercent; }
    /** AG-Anteil PV in Sachsen. */
    public BigDecimal careEmployerRateSaxonyPercent() { return careEmployerRateSaxonyPercent; }
    /** Kinderlosenzuschlag (nur AN, § 55 Abs. 3 SGB XI). */
    public BigDecimal careChildlessSurchargePercent() { return careChildlessSurchargePercent; }
    /**
     * Abschlag je Kind ab dem 2. Kind unter 25 (§ 55 Abs. 3 Satz 4 ff. SGB XI, ab 07/2023);
     * {@code null}, solange es keine Abschläge gibt.
     */
    public BigDecimal careChildDiscountPercent() { return careChildDiscountPercent; }

    public BigDecimal pensionRatePercent() { return pensionRatePercent; }
    public BigDecimal unemploymentRatePercent() { return unemploymentRatePercent; }
    /** BBG RV/AV West bzw. ab 2025 bundeseinheitlich, pro Monat. */
    public long contributionCeilingPensionMonthlyCents() { return contributionCeilingPensionMonthlyCents; }
    /** BBG RV/AV Ost pro Monat (bis 12/2024), sonst {@code null}. */
    public Long contributionCeilingPensionEastMonthlyCents() { return contributionCeilingPensionEastMonthlyCents; }

    /** Geringfügigkeitsgrenze G (§ 8 SGB IV). */
    public long minijobLimitMonthlyCents() { return minijobLimitMonthlyCents; }
    /** Obergrenze des Übergangsbereichs OG (§ 20 Abs. 2 SGB IV). */
    public long transitionZoneUpperLimitMonthlyCents() { return transitionZoneUpperLimitMonthlyCents; }
    /** Faktor F (§ 20 Abs. 2a SGB IV), 4 Nachkommastellen. */
    public BigDecimal transitionFactorF() { return transitionFactorF; }
    public TransitionFormula transitionFormula() { return transitionFormula; }
    /** AG-Pauschalbeitrag KV Minijob (§ 249b SGB V). */
    public BigDecimal minijobFlatRateHealthPercent() { return minijobFlatRateHealthPercent; }
    /** AG-Pauschalbeitrag RV Minijob (§ 172 Abs. 3 SGB VI). */
    public BigDecimal minijobFlatRatePensionPercent() { return minijobFlatRatePensionPercent; }
    /** Pauschsteuer Minijob (§ 40a Abs. 2 EStG). */
    public BigDecimal minijobFlatRateTaxPercent() { return minijobFlatRateTaxPercent; }
    /** Mindestbeitragsbemessungsgrundlage RV Minijob (§ 163 Abs. 8 SGB VI). */
    public long minijobMinimumPensionBaseCents() { return minijobMinimumPensionBaseCents; }

    /** Namen der vorläufigen (noch nicht amtlich verkündeten) Werte. */
    public Set<String> provisionalFields() { return provisionalFields; }
    public boolean isProvisional() { return !provisionalFields.isEmpty(); }
    /** Quellenangaben zu den Werten dieses Satzes. */
    public List<String> sources() { return sources; }

    // ---- abgeleitete Größen -------------------------------------------------------------------------

    /** BBG RV/AV des Rechtskreises; ab 2025 gibt es nur eine. */
    public long contributionCeilingPensionMonthlyCents(boolean eastLegalArea) {
        if (eastLegalArea && contributionCeilingPensionEastMonthlyCents != null) {
            return contributionCeilingPensionEastMonthlyCents;
        }
        return contributionCeilingPensionMonthlyCents;
    }

    /** AN-Anteil RV-Satz Minijob = RV-Satz − AG-Pauschale (z. B. 18,6 − 15 = 3,6). */
    public BigDecimal minijobPensionEmployeeRatePercent() {
        return pensionRatePercent.subtract(minijobFlatRatePensionPercent);
    }

    /** Monatlicher Höchstzuschuss KV zur PKV (§ 257 Abs. 2 SGB V) bei Entgelt ≥ BBG. */
    public long maxEmployerSubsidyHealthMonthlyCents() {
        return maxSubsidyHealthCents(contributionCeilingHealthCareMonthlyCents);
    }

    /** Monatlicher Höchstzuschuss PV zur privaten Pflegepflichtversicherung (§ 61 Abs. 2 SGB XI) bei Entgelt ≥ BBG. */
    public long maxEmployerSubsidyCareMonthlyCents(boolean saxony) {
        return maxSubsidyCareCents(contributionCeilingHealthCareMonthlyCents, saxony);
    }

    /** Höchstzuschuss KV für ein Arbeitsentgelt: round2(min(AE, BBG) × (allg. Satz + Ø-ZB) / 2 %). */
    public long maxSubsidyHealthCents(long earningsCents) {
        long base = Math.min(earningsCents, contributionCeilingHealthCareMonthlyCents);
        BigDecimal rate = healthGeneralRatePercent.add(healthAverageAdditionalRatePercent)
                .divide(BigDecimal.valueOf(2));
        return percentOf(base, rate);
    }

    /** Höchstzuschuss PV für ein Arbeitsentgelt: round2(min(AE, BBG) × AG-Satz PV %). */
    public long maxSubsidyCareCents(long earningsCents, boolean saxony) {
        long base = Math.min(earningsCents, contributionCeilingHealthCareMonthlyCents);
        return percentOf(base, saxony ? careEmployerRateSaxonyPercent : careEmployerRatePercent);
    }

    private static long percentOf(long cents, BigDecimal ratePercent) {
        return BigDecimal.valueOf(cents).multiply(ratePercent).movePointLeft(2)
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static <T> T req(T value, String name) {
        return Objects.requireNonNull(value, name);
    }

    private static long positive(long value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " muss > 0 sein");
        }
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SocialInsuranceParameters)) {
            return false;
        }
        SocialInsuranceParameters p = (SocialInsuranceParameters) o;
        return id.equals(p.id) && validFrom.equals(p.validFrom) && validTo.equals(p.validTo)
                && healthGeneralRatePercent.compareTo(p.healthGeneralRatePercent) == 0
                && healthReducedRatePercent.compareTo(p.healthReducedRatePercent) == 0
                && healthAverageAdditionalRatePercent.compareTo(p.healthAverageAdditionalRatePercent) == 0
                && contributionCeilingHealthCareMonthlyCents == p.contributionCeilingHealthCareMonthlyCents
                && compulsoryInsuranceLimitYearlyCents == p.compulsoryInsuranceLimitYearlyCents
                && careRatePercent.compareTo(p.careRatePercent) == 0
                && careEmployeeRatePercent.compareTo(p.careEmployeeRatePercent) == 0
                && careEmployerRatePercent.compareTo(p.careEmployerRatePercent) == 0
                && careEmployeeRateSaxonyPercent.compareTo(p.careEmployeeRateSaxonyPercent) == 0
                && careEmployerRateSaxonyPercent.compareTo(p.careEmployerRateSaxonyPercent) == 0
                && careChildlessSurchargePercent.compareTo(p.careChildlessSurchargePercent) == 0
                && cmp(careChildDiscountPercent, p.careChildDiscountPercent)
                && pensionRatePercent.compareTo(p.pensionRatePercent) == 0
                && unemploymentRatePercent.compareTo(p.unemploymentRatePercent) == 0
                && contributionCeilingPensionMonthlyCents == p.contributionCeilingPensionMonthlyCents
                && Objects.equals(contributionCeilingPensionEastMonthlyCents, p.contributionCeilingPensionEastMonthlyCents)
                && minijobLimitMonthlyCents == p.minijobLimitMonthlyCents
                && transitionZoneUpperLimitMonthlyCents == p.transitionZoneUpperLimitMonthlyCents
                && transitionFactorF.compareTo(p.transitionFactorF) == 0
                && transitionFormula == p.transitionFormula
                && minijobFlatRateHealthPercent.compareTo(p.minijobFlatRateHealthPercent) == 0
                && minijobFlatRatePensionPercent.compareTo(p.minijobFlatRatePensionPercent) == 0
                && minijobFlatRateTaxPercent.compareTo(p.minijobFlatRateTaxPercent) == 0
                && minijobMinimumPensionBaseCents == p.minijobMinimumPensionBaseCents
                && provisionalFields.equals(p.provisionalFields)
                && sources.equals(p.sources);
    }

    private static boolean cmp(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, validFrom, validTo);
    }

    @Override
    public String toString() {
        return "SocialInsuranceParameters[" + id + ", " + validFrom + ".." + validTo
                + (provisionalFields.isEmpty() ? "" : ", vorläufig: " + provisionalFields) + "]";
    }

    /** Builder; Prozentwerte bevorzugt als String ({@code "1.525"}), nie aus {@code double}. */
    public static final class Builder {
        private String id;
        private YearMonth validFrom;
        private YearMonth validTo;
        private BigDecimal healthGeneralRatePercent;
        private BigDecimal healthReducedRatePercent;
        private BigDecimal healthAverageAdditionalRatePercent;
        private long contributionCeilingHealthCareMonthlyCents;
        private long compulsoryInsuranceLimitYearlyCents;
        private BigDecimal careRatePercent;
        private BigDecimal careEmployeeRatePercent;
        private BigDecimal careEmployerRatePercent;
        private BigDecimal careEmployeeRateSaxonyPercent;
        private BigDecimal careEmployerRateSaxonyPercent;
        private BigDecimal careChildlessSurchargePercent;
        private BigDecimal careChildDiscountPercent;
        private BigDecimal pensionRatePercent;
        private BigDecimal unemploymentRatePercent;
        private long contributionCeilingPensionMonthlyCents;
        private Long contributionCeilingPensionEastMonthlyCents;
        private long minijobLimitMonthlyCents;
        private long transitionZoneUpperLimitMonthlyCents;
        private BigDecimal transitionFactorF;
        private TransitionFormula transitionFormula;
        private BigDecimal minijobFlatRateHealthPercent;
        private BigDecimal minijobFlatRatePensionPercent;
        private BigDecimal minijobFlatRateTaxPercent;
        private long minijobMinimumPensionBaseCents;
        private final Set<String> provisionalFields = new LinkedHashSet<>();
        private final List<String> sources = new ArrayList<>();

        private Builder() {
        }

        public Builder id(String v) { this.id = v; return this; }
        public Builder validFrom(YearMonth v) { this.validFrom = v; return this; }
        public Builder validTo(YearMonth v) { this.validTo = v; return this; }
        public Builder validFrom(String v) { return validFrom(YearMonth.parse(v)); }
        public Builder validTo(String v) { return validTo(YearMonth.parse(v)); }
        public Builder healthGeneralRatePercent(String v) { this.healthGeneralRatePercent = new BigDecimal(v); return this; }
        public Builder healthReducedRatePercent(String v) { this.healthReducedRatePercent = new BigDecimal(v); return this; }
        public Builder healthAverageAdditionalRatePercent(String v) { this.healthAverageAdditionalRatePercent = new BigDecimal(v); return this; }
        public Builder contributionCeilingHealthCareMonthlyCents(long v) { this.contributionCeilingHealthCareMonthlyCents = v; return this; }
        public Builder compulsoryInsuranceLimitYearlyCents(long v) { this.compulsoryInsuranceLimitYearlyCents = v; return this; }
        public Builder careRatePercent(String v) { this.careRatePercent = new BigDecimal(v); return this; }
        public Builder careEmployeeRatePercent(String v) { this.careEmployeeRatePercent = new BigDecimal(v); return this; }
        public Builder careEmployerRatePercent(String v) { this.careEmployerRatePercent = new BigDecimal(v); return this; }
        public Builder careEmployeeRateSaxonyPercent(String v) { this.careEmployeeRateSaxonyPercent = new BigDecimal(v); return this; }
        public Builder careEmployerRateSaxonyPercent(String v) { this.careEmployerRateSaxonyPercent = new BigDecimal(v); return this; }
        public Builder careChildlessSurchargePercent(String v) { this.careChildlessSurchargePercent = new BigDecimal(v); return this; }
        /** {@code null} = keine Kinderabschläge (vor 07/2023). */
        public Builder careChildDiscountPercent(String v) { this.careChildDiscountPercent = v == null ? null : new BigDecimal(v); return this; }
        public Builder pensionRatePercent(String v) { this.pensionRatePercent = new BigDecimal(v); return this; }
        public Builder unemploymentRatePercent(String v) { this.unemploymentRatePercent = new BigDecimal(v); return this; }
        public Builder contributionCeilingPensionMonthlyCents(long v) { this.contributionCeilingPensionMonthlyCents = v; return this; }
        /** {@code null} = keine getrennte BBG Ost (ab 2025). */
        public Builder contributionCeilingPensionEastMonthlyCents(Long v) { this.contributionCeilingPensionEastMonthlyCents = v; return this; }
        public Builder minijobLimitMonthlyCents(long v) { this.minijobLimitMonthlyCents = v; return this; }
        public Builder transitionZoneUpperLimitMonthlyCents(long v) { this.transitionZoneUpperLimitMonthlyCents = v; return this; }
        public Builder transitionFactorF(String v) { this.transitionFactorF = new BigDecimal(v); return this; }
        public Builder transitionFormula(TransitionFormula v) { this.transitionFormula = v; return this; }
        public Builder minijobFlatRateHealthPercent(String v) { this.minijobFlatRateHealthPercent = new BigDecimal(v); return this; }
        public Builder minijobFlatRatePensionPercent(String v) { this.minijobFlatRatePensionPercent = new BigDecimal(v); return this; }
        public Builder minijobFlatRateTaxPercent(String v) { this.minijobFlatRateTaxPercent = new BigDecimal(v); return this; }
        public Builder minijobMinimumPensionBaseCents(long v) { this.minijobMinimumPensionBaseCents = v; return this; }
        public Builder provisional(String... fieldNames) {
            Collections.addAll(this.provisionalFields, fieldNames);
            return this;
        }
        public Builder clearProvisional() { this.provisionalFields.clear(); return this; }
        public Builder source(String... v) {
            Collections.addAll(this.sources, v);
            return this;
        }
        public Builder clearSources() { this.sources.clear(); return this; }

        public SocialInsuranceParameters build() {
            return new SocialInsuranceParameters(this);
        }
    }
}
