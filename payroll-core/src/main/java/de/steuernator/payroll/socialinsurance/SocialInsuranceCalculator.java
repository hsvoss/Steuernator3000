package de.steuernator.payroll.socialinsurance;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

import de.steuernator.payroll.EmploymentType;
import de.steuernator.payroll.HealthInsuranceInput;
import de.steuernator.payroll.parameters.ParameterRepository;
import de.steuernator.payroll.parameters.SocialInsuranceParameters;
import de.steuernator.payroll.parameters.TransitionFormula;

/**
 * Sozialversicherungsbeiträge eines Monats, getrennt nach Arbeitnehmer- und Arbeitgeberanteil.
 *
 * <p>Fachliche Grundlage: {@code docs/domain/sozialversicherung-rechengroessen.md}, Abschnitte 3 (PV),
 * 5 (Übergangsbereich, Fassungen A und B), 6 (Minijob), 7 (PKV-Zuschuss), 8 (regulär) und 9 (Algorithmus).
 *
 * <p>Rundung: kaufmännisch ({@link RoundingMode#HALF_UP}) auf Cent je Beitrag und Versicherungszweig;
 * Zwischenergebnisse (Quotienten, Klammerausdrücke des Übergangsbereichs) werden nicht gerundet
 * (§ 1 Abs. 2 BVV), beitragspflichtige Einnahmen im Übergangsbereich werden auf Cent gerundet.
 * Alle Rechnungen intern in Cent als {@link BigDecimal}.
 *
 * <p>Zustandslos und threadsicher.
 */
public final class SocialInsuranceCalculator {

    /** Genauigkeit für nicht abbrechende Divisionen (34 Stellen, ≥ 20 laut Doku). */
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final int MAX_CHILD_DISCOUNTS = 4;

    private final ParameterRepository repository;

    public SocialInsuranceCalculator(ParameterRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    /** Berechnet die Beiträge mit den Rechengrößen des Monats {@code in.month()}. */
    public SocialInsuranceResult calculate(SocialInsuranceInput in) {
        return calculate(in, repository.forMonth(in.month()));
    }

    /** Berechnet die Beiträge mit den übergebenen Rechengrößen. */
    public SocialInsuranceResult calculate(SocialInsuranceInput in, SocialInsuranceParameters p) {
        Objects.requireNonNull(in, "in");
        Objects.requireNonNull(p, "p");
        if (!p.covers(in.month())) {
            throw new IllegalArgumentException(p + " gilt nicht für " + in.month());
        }
        switch (classify(in.earningsCents(), p)) {
            case MINIJOB:
                return minijob(in, p);
            case TRANSITION_ZONE:
                return p.transitionFormula() == TransitionFormula.A ? transitionA(in, p) : transitionB(in, p);
            default:
                return regular(in, p);
        }
    }

    /** Beschäftigungsart nach Abschnitt 5.2: AE ≤ G → Minijob, AE ≤ OG → Übergangsbereich, sonst regulär. */
    public static EmploymentType classify(long earningsCents, SocialInsuranceParameters p) {
        if (earningsCents <= p.minijobLimitMonthlyCents()) {
            return EmploymentType.MINIJOB;
        }
        if (earningsCents <= p.transitionZoneUpperLimitMonthlyCents()) {
            return EmploymentType.TRANSITION_ZONE;
        }
        return EmploymentType.REGULAR;
    }

    // ---- regulär (Abschnitt 8) -----------------------------------------------------------------------

    private SocialInsuranceResult regular(SocialInsuranceInput in, SocialInsuranceParameters p) {
        long ae = in.earningsCents();
        long kvBase = Math.min(ae, p.contributionCeilingHealthCareMonthlyCents());
        long rvBase = Math.min(ae, p.contributionCeilingPensionMonthlyCents(in.eastLegalArea()));
        SocialInsuranceResult.Builder r = SocialInsuranceResult.builder(EmploymentType.REGULAR)
                .earningsCents(ae)
                .healthCareAssessmentBaseCents(kvBase)
                .pensionUnemploymentAssessmentBaseCents(rvBase);

        if (in.healthInsurance().type().isStatutory()) {
            BigDecimal zb = additionalRate(in.healthInsurance(), p);
            BigDecimal kvRateAn = p.healthGeneralRatePercent().add(zb).divide(TWO);
            long kv = percent(kvBase, kvRateAn);                      // halber Satz, eine Rundung
            CareRates care = careRates(in, p);
            r.additionalContributionRatePercent(zb)
                    .healthEmployeeRatePercent(kvRateAn).careEmployeeRatePercent(care.employeeTotal())
                    .employeeHealthCents(kv).employerHealthCents(kv)
                    // AN-Satz inkl. Zuschlag/Abschlag: eine Rundung (§ 2 Abs. 1 Satz 4 BVV, ADR 0005 Nr. 3)
                    .employeeCareCents(percent(kvBase, care.employeeTotal()))
                    .employerCareCents(percent(kvBase, care.employer));
        } else {
            privateInsurance(in, p, ae, true, r);
        }
        pensionAndUnemploymentRegular(in, p, rvBase, r);
        return r.build();
    }

    private static void pensionAndUnemploymentRegular(SocialInsuranceInput in, SocialInsuranceParameters p,
                                                      long rvBase, SocialInsuranceResult.Builder r) {
        BigDecimal rvRateAn = p.pensionRatePercent().divide(TWO);
        BigDecimal avRateAn = p.unemploymentRatePercent().divide(TWO);
        if (in.pensionInsured()) {
            long rv = percent(rvBase, rvRateAn);
            r.employeePensionCents(rv).employerPensionCents(rv).pensionEmployeeRatePercent(rvRateAn);
        } else {
            r.pensionEmployeeRatePercent(BigDecimal.ZERO);
        }
        if (in.unemploymentInsured()) {
            long av = percent(rvBase, avRateAn);
            r.employeeUnemploymentCents(av).employerUnemploymentCents(av).unemploymentEmployeeRatePercent(avRateAn);
        } else {
            r.unemploymentEmployeeRatePercent(BigDecimal.ZERO);
        }
    }

    // ---- Übergangsbereich Fassung A, 07/2019–09/2022 (Abschnitt 5.3) ----------------------------------

    private SocialInsuranceResult transitionA(SocialInsuranceInput in, SocialInsuranceParameters p) {
        long ae = in.earningsCents();
        long be = assessmentBaseTotal(ae, p);
        BigDecimal beBd = BigDecimal.valueOf(be);
        SocialInsuranceResult.Builder r = SocialInsuranceResult.builder(EmploymentType.TRANSITION_ZONE)
                .earningsCents(ae).healthCareAssessmentBaseCents(be).pensionUnemploymentAssessmentBaseCents(be);

        if (in.healthInsurance().type().isStatutory()) {
            BigDecimal zb = additionalRate(in.healthInsurance(), p);
            BigDecimal kvTotalRate = p.healthGeneralRatePercent().add(zb);
            BigDecimal kvRateAg = kvTotalRate.divide(TWO);
            long kvTotal = halvedTotal(beBd, kvTotalRate);            // 2 × round2(BE × Satz / 2)
            long kvAg = percent(ae, kvRateAg);                        // AG: halber Beitrag auf AE
            CareRates care = careRates(in, p);
            long pvTotal = halvedTotal(beBd, p.careRatePercent());
            long pvAg = percent(ae, care.employer);
            long surcharge = percent(beBd, care.surcharge);           // Zuschlag auf BE (Satz 5 a. F.)
            r.additionalContributionRatePercent(zb)
                    .healthEmployeeRatePercent(kvRateAg).careEmployeeRatePercent(care.employeeTotal())
                    .employeeHealthCents(kvTotal - kvAg).employerHealthCents(kvAg)
                    .employeeCareCents(pvTotal - pvAg + surcharge).employerCareCents(pvAg);
        } else {
            privateInsurance(in, p, ae, true, r);
        }
        if (in.pensionInsured()) {
            long rvTotal = halvedTotal(beBd, p.pensionRatePercent());
            long rvAg = percent(ae, p.pensionRatePercent().divide(TWO));
            r.employeePensionCents(rvTotal - rvAg).employerPensionCents(rvAg)
                    .pensionEmployeeRatePercent(p.pensionRatePercent().divide(TWO));
        } else {
            r.pensionEmployeeRatePercent(BigDecimal.ZERO);
        }
        if (in.unemploymentInsured()) {
            long avTotal = halvedTotal(beBd, p.unemploymentRatePercent());
            long avAg = percent(ae, p.unemploymentRatePercent().divide(TWO));
            r.employeeUnemploymentCents(avTotal - avAg).employerUnemploymentCents(avAg)
                    .unemploymentEmployeeRatePercent(p.unemploymentRatePercent().divide(TWO));
        } else {
            r.unemploymentEmployeeRatePercent(BigDecimal.ZERO);
        }
        return r.build();
    }

    // ---- Übergangsbereich Fassung B, ab 10/2022 (Abschnitt 5.4) ---------------------------------------

    private SocialInsuranceResult transitionB(SocialInsuranceInput in, SocialInsuranceParameters p) {
        long ae = in.earningsCents();
        long beTotal = assessmentBaseTotal(ae, p);
        long beEmployee = assessmentBaseEmployee(ae, p);
        BigDecimal beT = BigDecimal.valueOf(beTotal);
        BigDecimal beE = BigDecimal.valueOf(beEmployee);
        SocialInsuranceResult.Builder r = SocialInsuranceResult.builder(EmploymentType.TRANSITION_ZONE)
                .earningsCents(ae).healthCareAssessmentBaseCents(beTotal)
                .pensionUnemploymentAssessmentBaseCents(beTotal).employeeAssessmentBaseCents(beEmployee);

        if (in.healthInsurance().type().isStatutory()) {
            BigDecimal zb = additionalRate(in.healthInsurance(), p);
            BigDecimal kvTotalRate = p.healthGeneralRatePercent().add(zb);
            BigDecimal kvRateAn = kvTotalRate.divide(TWO);
            long kvTotal = halvedTotal(beT, kvTotalRate);             // Satz 1
            long kvAn = percent(beE, kvRateAn);                       // Satz 3
            CareRates care = careRates(in, p);
            long pvTotal = halvedTotal(beT, p.careRatePercent());
            long pvAnBase = percent(beE, care.employeeBase);          // Sachsen: AN-Satz Sachsen
            long pvAg = pvTotal - pvAnBase;                           // AG bleibt ohne Zuschlag/Abschlag
            long surcharge = percent(beT, care.surcharge);            // Satz 6: Zuschlag auf BE_gesamt
            long discount = percent(beE, care.discount);              // Satz 7: Abschläge auf BE_AN
            r.additionalContributionRatePercent(zb)
                    .healthEmployeeRatePercent(kvRateAn).careEmployeeRatePercent(care.employeeTotal())
                    .employeeHealthCents(kvAn).employerHealthCents(kvTotal - kvAn)
                    .employeeCareCents(pvAnBase + surcharge - discount).employerCareCents(pvAg);
        } else {
            privateInsurance(in, p, ae, true, r);
        }
        if (in.pensionInsured()) {
            BigDecimal rateAn = p.pensionRatePercent().divide(TWO);
            long total = halvedTotal(beT, p.pensionRatePercent());
            long an = percent(beE, rateAn);
            r.employeePensionCents(an).employerPensionCents(total - an).pensionEmployeeRatePercent(rateAn);
        } else {
            r.pensionEmployeeRatePercent(BigDecimal.ZERO);
        }
        if (in.unemploymentInsured()) {
            BigDecimal rateAn = p.unemploymentRatePercent().divide(TWO);
            long total = halvedTotal(beT, p.unemploymentRatePercent());
            long an = percent(beE, rateAn);
            r.employeeUnemploymentCents(an).employerUnemploymentCents(total - an).unemploymentEmployeeRatePercent(rateAn);
        } else {
            r.unemploymentEmployeeRatePercent(BigDecimal.ZERO);
        }
        return r.build();
    }

    /**
     * Beitragspflichtige Einnahme für den Gesamtbeitrag (§ 20 Abs. 2a Satz 1 SGB IV, beide Fassungen):
     * {@code F × G + (OG/(OG−G) − G/(OG−G) × F) × (AE − G)}, auf Cent kaufmännisch gerundet.
     */
    public static long assessmentBaseTotal(long earningsCents, SocialInsuranceParameters p) {
        BigDecimal g = BigDecimal.valueOf(p.minijobLimitMonthlyCents());
        BigDecimal og = BigDecimal.valueOf(p.transitionZoneUpperLimitMonthlyCents());
        BigDecimal f = p.transitionFactorF();
        BigDecimal span = og.subtract(g);
        BigDecimal coefficient = og.divide(span, MC).subtract(g.divide(span, MC).multiply(f, MC), MC);
        BigDecimal be = f.multiply(g, MC)
                .add(coefficient.multiply(BigDecimal.valueOf(earningsCents).subtract(g), MC), MC);
        return be.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /**
     * Beitragspflichtige Einnahme für den AN-Anteil (§ 20 Abs. 2a Satz 6 SGB IV, ab 10/2022):
     * {@code OG/(OG−G) × (AE − G)}, auf Cent kaufmännisch gerundet.
     */
    public static long assessmentBaseEmployee(long earningsCents, SocialInsuranceParameters p) {
        BigDecimal g = BigDecimal.valueOf(p.minijobLimitMonthlyCents());
        BigDecimal og = BigDecimal.valueOf(p.transitionZoneUpperLimitMonthlyCents());
        BigDecimal be = og.divide(og.subtract(g), MC).multiply(BigDecimal.valueOf(earningsCents).subtract(g), MC);
        return be.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    // ---- Minijob (Abschnitt 6) ------------------------------------------------------------------------

    private SocialInsuranceResult minijob(SocialInsuranceInput in, SocialInsuranceParameters p) {
        long ae = in.earningsCents();
        SocialInsuranceResult.Builder r = SocialInsuranceResult.builder(EmploymentType.MINIJOB)
                .earningsCents(ae).healthCareAssessmentBaseCents(ae)
                .healthEmployeeRatePercent(BigDecimal.ZERO).careEmployeeRatePercent(BigDecimal.ZERO)
                .unemploymentEmployeeRatePercent(BigDecimal.ZERO);
        boolean statutory = in.healthInsurance().type().isStatutory();
        if (statutory) {
            r.additionalContributionRatePercent(additionalRate(in.healthInsurance(), p));
        }
        if (ae == 0) {
            // Kein Arbeitsentgelt: keine Beschäftigung gegen Entgelt, keine Beiträge (auch keine Mindestbemessung).
            r.pensionUnemploymentAssessmentBaseCents(0).pensionEmployeeRatePercent(BigDecimal.ZERO)
                    .employerFlatRateTaxCents(0L);
            if (!statutory) {
                privateInsurance(in, p, ae, false, r);
            }
            return r.build();
        }
        if (statutory) {
            r.employerHealthCents(percent(ae, p.minijobFlatRateHealthPercent()));   // § 249b SGB V
        } else {
            privateInsurance(in, p, ae, false, r);                                 // kein AG-Zuschuss
        }
        long rvAg = percent(ae, p.minijobFlatRatePensionPercent());                // § 172 Abs. 3 SGB VI
        if (in.pensionInsured()) {
            long base = Math.max(ae, p.minijobMinimumPensionBaseCents());          // § 163 Abs. 8 SGB VI
            long rvTotal = percent(base, p.pensionRatePercent());
            r.pensionUnemploymentAssessmentBaseCents(base)
                    .employeePensionCents(rvTotal - rvAg).employerPensionCents(rvAg)
                    .pensionEmployeeRatePercent(p.minijobPensionEmployeeRatePercent());
        } else {
            // Befreiung nach § 6 Abs. 1b SGB VI: AG-Pauschale bleibt, kein AN-Anteil
            r.pensionUnemploymentAssessmentBaseCents(ae).employerPensionCents(rvAg)
                    .pensionEmployeeRatePercent(BigDecimal.ZERO);
        }
        r.employerFlatRateTaxCents(percent(ae, p.minijobFlatRateTaxPercent()));    // § 40a Abs. 2 EStG
        return r.build();
    }

    // ---- PKV (Abschnitt 7) ----------------------------------------------------------------------------

    /**
     * PKV: keine KV/PV-Beiträge; Arbeitgeberzuschuss mit getrennten Höchstzuschüssen KV/PV; AN-Eigenanteil =
     * Prämie − Zuschuss. {@code subsidyAllowed = false} bei Minijob (kein Zuschuss nach § 257 SGB V).
     */
    private static void privateInsurance(SocialInsuranceInput in, SocialInsuranceParameters p, long ae,
                                         boolean subsidyAllowed, SocialInsuranceResult.Builder r) {
        HealthInsuranceInput h = in.healthInsurance();
        long premium = h.privateMonthlyPremiumCents() == null ? 0L : h.privateMonthlyPremiumCents();
        long subsidyHealth = 0;
        long subsidyCare = 0;
        if (subsidyAllowed && h.employerSubsidy() && premium > 0) {
            long maxHealth = p.maxSubsidyHealthCents(ae);
            long maxCare = p.maxSubsidyCareCents(ae, in.saxony());
            Long care = h.privateMonthlyCarePremiumCents();
            if (care != null) {
                subsidyHealth = Math.min(half(premium - care), maxHealth);
                subsidyCare = Math.min(half(care), maxCare);
            } else {
                // Übergangsregel (Doku Abschnitt 7); die API lehnt diesen Fall mit 400 ab (ADR 0005 Nr. 11).
                long total = Math.min(half(premium), maxHealth + maxCare);
                subsidyHealth = Math.min(total, maxHealth);
                subsidyCare = total - subsidyHealth;
            }
        }
        r.employeeHealthCents(0).employeeCareCents(0).employerHealthCents(subsidyHealth).employerCareCents(subsidyCare)
                .employeePrivatePremiumCents(premium - subsidyHealth - subsidyCare)
                .employerSubsidyHealthCents(subsidyHealth).employerSubsidyCareCents(subsidyCare)
                .healthEmployeeRatePercent(null).careEmployeeRatePercent(null).additionalContributionRatePercent(null);
    }

    // ---- Pflegeversicherung (Abschnitt 3.2) -----------------------------------------------------------

    private static CareRates careRates(SocialInsuranceInput in, SocialInsuranceParameters p) {
        BigDecimal employeeBase = in.saxony() ? p.careEmployeeRateSaxonyPercent() : p.careEmployeeRatePercent();
        BigDecimal employer = in.saxony() ? p.careEmployerRateSaxonyPercent() : p.careEmployerRatePercent();
        BigDecimal surcharge = in.childlessSurcharge() ? p.careChildlessSurchargePercent() : BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        if (p.careChildDiscountPercent() != null && in.parent()) {
            int count = childDiscountCount(in.childrenUnder25());
            discount = p.careChildDiscountPercent().multiply(BigDecimal.valueOf(count));
        }
        return new CareRates(employeeBase, employer, surcharge, discount);
    }

    /** Anzahl der PV-Abschläge = min(max(Kinder unter 25 − 1, 0), 4) (= PAP {@code PVA}). */
    public static int childDiscountCount(int childrenUnder25) {
        return Math.min(Math.max(childrenUnder25 - 1, 0), MAX_CHILD_DISCOUNTS);
    }

    private static final class CareRates {
        final BigDecimal employeeBase;
        final BigDecimal employer;
        final BigDecimal surcharge;
        final BigDecimal discount;

        CareRates(BigDecimal employeeBase, BigDecimal employer, BigDecimal surcharge, BigDecimal discount) {
            this.employeeBase = employeeBase;
            this.employer = employer;
            this.surcharge = surcharge;
            this.discount = discount;
        }

        BigDecimal employeeTotal() {
            return employeeBase.add(surcharge).subtract(discount);
        }
    }

    // ---- Hilfsfunktionen ------------------------------------------------------------------------------

    private static BigDecimal additionalRate(HealthInsuranceInput h, SocialInsuranceParameters p) {
        return h.additionalContributionRatePercent() != null ? h.additionalContributionRatePercent()
                : p.healthAverageAdditionalRatePercent();
    }

    /** {@code round2(cents × ratePercent / 100)} kaufmännisch, in Cent. */
    static long percent(long cents, BigDecimal ratePercent) {
        return percent(BigDecimal.valueOf(cents), ratePercent);
    }

    static long percent(BigDecimal cents, BigDecimal ratePercent) {
        return cents.multiply(ratePercent).movePointLeft(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /** Gesamtbeitrag „halber Satz, runden, verdoppeln“: {@code 2 × round2(BE × Satz / 2)}. */
    static long halvedTotal(BigDecimal baseCents, BigDecimal totalRatePercent) {
        return 2 * percent(baseCents, totalRatePercent.divide(TWO));
    }

    /** Hälfte eines Centbetrags, kaufmännisch gerundet. */
    static long half(long cents) {
        return BigDecimal.valueOf(cents).divide(TWO).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
