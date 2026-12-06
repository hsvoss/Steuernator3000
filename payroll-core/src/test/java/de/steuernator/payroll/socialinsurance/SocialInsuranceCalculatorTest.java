package de.steuernator.payroll.socialinsurance;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

import de.steuernator.payroll.EmploymentType;
import de.steuernator.payroll.HealthInsuranceInput;
import de.steuernator.payroll.HealthInsuranceType;
import de.steuernator.payroll.parameters.HardcodedParameterRepository;

/**
 * Referenzfälle R1–R10 ({@code docs/domain/sozialversicherung-rechengroessen.md} Abschnitt 10) und Grenzfälle.
 * Alle Erwartungswerte von Hand nach den Formeln der Abschnitte 5–8 nachgerechnet (Cent).
 */
class SocialInsuranceCalculatorTest {

    private static final YearMonth MAY_2026 = YearMonth.of(2026, 5);

    private final SocialInsuranceCalculator calc = new SocialInsuranceCalculator(new HardcodedParameterRepository());

    private static SocialInsuranceInput.Builder gkv(YearMonth month, long earningsCents, String zb) {
        return SocialInsuranceInput.builder().month(month).earningsCents(earningsCents)
                .healthInsurance(HealthInsuranceInput.statutory(zb));
    }

    /** Eltern mit einem Kind (kein Zuschlag, kein Abschlag). */
    private static SocialInsuranceInput.Builder oneChild(YearMonth month, long earningsCents, String zb) {
        return gkv(month, earningsCents, zb).parent(true).childrenUnder25(1);
    }

    // ---- Referenzfälle ----------------------------------------------------------------------------------

    @Test
    void r1TransitionZone2026OneChild() {
        SocialInsuranceResult r = calc.calculate(oneChild(MAY_2026, 100_000, "3.0").build());
        assertThat(r.employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(r.healthCareAssessmentBaseCents()).isEqualTo(85_406L);
        assertThat(r.employeeAssessmentBaseCents()).isEqualTo(56_836L);
        assertBranch("KV", r.employeeHealthCents(), r.employerHealthCents(), 5_002, 10_030);
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 1_023, 2_051);
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 5_286, 10_600);
        assertBranch("AV", r.employeeUnemploymentCents(), r.employerUnemploymentCents(), 739, 1_481);
        assertThat(r.employeeTotalCents()).isEqualTo(12_050L);
    }

    @Test
    void r2TransitionZoneChildlessSurchargeOnTotalBase() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 100_000, "3.0").childlessSurcharge(true).build());
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 1_535, 2_051);
        assertThat(r.employeeCareCents() + r.employerCareCents()).isEqualTo(3_586L);
    }

    @Test
    void r3TransitionZoneSaxony() {
        SocialInsuranceResult r = calc.calculate(oneChild(MAY_2026, 100_000, "3.0").saxony(true).build());
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 1_307, 1_767);
    }

    @Test
    void r4TransitionZoneThreeChildrenDiscountOnEmployeeBase() {
        SocialInsuranceResult r = calc.calculate(oneChild(MAY_2026, 100_000, "3.0").childrenUnder25(3).build());
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 739, 2_051);
    }

    @Test
    void r5TransitionZoneFormulaA2021() {
        SocialInsuranceResult r = calc.calculate(
                gkv(YearMonth.of(2021, 6), 100_000, "1.3").childlessSurcharge(true).build());
        assertThat(r.employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(r.healthCareAssessmentBaseCents()).isEqualTo(96_044L);
        assertThat(r.employeeAssessmentBaseCents()).isNull();
        assertBranch("KV", r.employeeHealthCents(), r.employerHealthCents(), 7_320, 7_950);
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 1_645, 1_525);
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 8_564, 9_300);
        assertBranch("AV", r.employeeUnemploymentCents(), r.employerUnemploymentCents(), 1_106, 1_200);
    }

    @Test
    void r6Regular2026Childless() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 450_000, "2.9").childlessSurcharge(true).build());
        assertThat(r.employmentType()).isEqualTo(EmploymentType.REGULAR);
        assertBranch("KV", r.employeeHealthCents(), r.employerHealthCents(), 39_375, 39_375);
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 10_800, 8_100);
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 41_850, 41_850);
        assertBranch("AV", r.employeeUnemploymentCents(), r.employerUnemploymentCents(), 5_850, 5_850);
        assertThat(r.careEmployeeRatePercent()).isEqualByComparingTo("2.4");
        assertThat(r.healthEmployeeRatePercent()).isEqualByComparingTo("8.75");
    }

    @Test
    void r7RegularAboveCeilingSaxonyThreeChildren() {
        SocialInsuranceResult r = calc.calculate(
                oneChild(MAY_2026, 700_000, "2.5").saxony(true).childrenUnder25(3).build());
        assertThat(r.healthCareAssessmentBaseCents()).isEqualTo(581_250L);
        assertThat(r.employeeHealthCents()).isEqualTo(49_697L);
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 10_463, 7_556);
        assertThat(r.employeePensionCents()).isEqualTo(65_100L);
        assertThat(r.employeeUnemploymentCents()).isEqualTo(9_100L);
    }

    @Test
    void r8MinijobAtLimit() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 60_300, null).build());
        assertThat(r.employmentType()).isEqualTo(EmploymentType.MINIJOB);
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 2_171, 9_045);
        assertThat(r.employerHealthCents()).isEqualTo(7_839L);
        assertThat(r.employerFlatRateTaxCents()).isEqualTo(1_206L);
        assertThat(r.employeeTotalCents()).isEqualTo(2_171L);
        assertThat(r.employerCareCents() + r.employerUnemploymentCents()).isEqualTo(0L);
    }

    @Test
    void r9MinijobMinimumPensionBase() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 15_000, null).build());
        assertThat(r.pensionUnemploymentAssessmentBaseCents()).isEqualTo(17_500L);
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 1_005, 2_250);
    }

    @Test
    void r10PrivateInsuranceSubsidy() {
        SocialInsuranceResult r = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(800_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, 8_000L, true)).build());
        assertThat(r.employerSubsidyHealthCents()).isEqualTo(35_000L);
        assertThat(r.employerSubsidyCareCents()).isEqualTo(4_000L);
        assertThat(r.employeePrivatePremiumCents()).isEqualTo(39_000L);
        assertThat(r.employeeHealthCents() + r.employeeCareCents()).isEqualTo(0L);
        assertThat(r.employeePensionCents()).isEqualTo(74_400L);
    }

    // ---- Grenzen Minijob / Übergangsbereich --------------------------------------------------------------

    @Test
    void minijobLimitPlusOneCentIsTransitionZoneWithAlmostNoEmployeeContributions() {
        SocialInsuranceResult r = calc.calculate(oneChild(MAY_2026, 60_301, null).build());
        assertThat(r.employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(r.employeeAssessmentBaseCents()).isEqualTo(1L);
        assertThat(r.healthCareAssessmentBaseCents()).isEqualTo(39_914L);
        assertThat(r.employeeTotalCents()).isEqualTo(0L);
        assertThat(calc.calculate(oneChild(MAY_2026, 60_299, null).build()).employmentType())
                .isEqualTo(EmploymentType.MINIJOB);
    }

    @Test
    void upperLimitOfTransitionZoneEqualsRegularContribution() {
        SocialInsuranceResult atLimit = calc.calculate(oneChild(MAY_2026, 200_000, "2.9").build());
        assertThat(atLimit.employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(atLimit.healthCareAssessmentBaseCents()).isEqualTo(200_000L);
        assertThat(atLimit.employeeAssessmentBaseCents()).isEqualTo(200_000L);
        assertThat(atLimit.employeeHealthCents()).isEqualTo(17_500L);
        assertThat(atLimit.employerHealthCents()).isEqualTo(17_500L);
        assertThat(atLimit.employeePensionCents()).isEqualTo(18_600L);
        SocialInsuranceResult above = calc.calculate(oneChild(MAY_2026, 200_001, "2.9").build());
        assertThat(above.employmentType()).isEqualTo(EmploymentType.REGULAR);
        assertThat(above.employeeHealthCents()).isEqualTo(17_500L);
    }

    @Test
    void september2022FormulaAWithOldLimitsAndOctober2022Minijob() {
        SocialInsuranceResult sep = calc.calculate(oneChild(YearMonth.of(2022, 9), 50_000, null).build());
        assertThat(sep.employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(sep.healthCareAssessmentBaseCents()).isEqualTo(39_450L);
        assertBranch("KV", sep.employeeHealthCents(), sep.employerHealthCents(), 2_297, 3_975);
        assertBranch("PV", sep.employeeCareCents(), sep.employerCareCents(), 441, 763);
        assertBranch("RV", sep.employeePensionCents(), sep.employerPensionCents(), 2_688, 4_650);
        assertBranch("AV", sep.employeeUnemploymentCents(), sep.employerUnemploymentCents(), 346, 600);

        SocialInsuranceResult oct = calc.calculate(oneChild(YearMonth.of(2022, 10), 50_000, null).build());
        assertThat(oct.employmentType()).isEqualTo(EmploymentType.MINIJOB);
        assertThat(calc.calculate(oneChild(YearMonth.of(2022, 10), 150_000, null).build()).employmentType())
                .isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(calc.calculate(oneChild(YearMonth.of(2022, 9), 150_000, null).build()).employmentType())
                .isEqualTo(EmploymentType.REGULAR);
    }

    @Test
    void zeroEarningsMeansNoContributions() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 0, null).build());
        assertThat(r.employeeTotalCents()).isEqualTo(0L);
        assertThat(r.employerSocialInsuranceCents()).isEqualTo(0L);
    }

    // ---- BBG --------------------------------------------------------------------------------------------

    @Test
    void contributionCeilings2026() {
        SocialInsuranceResult atKv = calc.calculate(oneChild(MAY_2026, 581_250, "2.9").build());
        SocialInsuranceResult aboveKv = calc.calculate(oneChild(MAY_2026, 581_251, "2.9").build());
        assertThat(atKv.employeeHealthCents()).isEqualTo(50_859L);
        assertThat(aboveKv.employeeHealthCents()).isEqualTo(50_859L);
        assertThat(aboveKv.employeeCareCents()).isEqualTo(10_463L);
        SocialInsuranceResult atRv = calc.calculate(oneChild(MAY_2026, 845_000, "2.9").build());
        SocialInsuranceResult aboveRv = calc.calculate(oneChild(MAY_2026, 900_000, "2.9").build());
        assertThat(atRv.employeePensionCents()).isEqualTo(78_585L);
        assertThat(aboveRv.employeePensionCents()).isEqualTo(78_585L);
        assertThat(aboveRv.employeeUnemploymentCents()).isEqualTo(10_985L);
        assertThat(aboveRv.pensionUnemploymentAssessmentBaseCents()).isEqualTo(845_000L);
    }

    @Test
    void eastWest2024VersusUnified2025() {
        SocialInsuranceResult west = calc.calculate(oneChild(YearMonth.of(2024, 5), 800_000, null).build());
        SocialInsuranceResult east = calc.calculate(oneChild(YearMonth.of(2024, 5), 800_000, null)
                .eastLegalArea(true).build());
        assertThat(west.employeePensionCents()).isEqualTo(70_215L);
        assertThat(east.employeePensionCents()).isEqualTo(69_285L);
        assertThat(west.employeeUnemploymentCents()).isEqualTo(9_815L);
        assertThat(east.employeeUnemploymentCents()).isEqualTo(9_685L);
        SocialInsuranceResult west25 = calc.calculate(oneChild(YearMonth.of(2025, 5), 800_000, null).build());
        SocialInsuranceResult east25 = calc.calculate(oneChild(YearMonth.of(2025, 5), 800_000, null)
                .eastLegalArea(true).build());
        assertThat(west25.employeePensionCents()).isEqualTo(74_400L);
        assertThat(east25.employeePensionCents()).isEqualTo(74_400L);
    }

    // ---- Pflegeversicherung -----------------------------------------------------------------------------

    @Test
    void childDiscountsOneToSixChildren2026() {
        long[] expected = {8_100, 6_975, 5_850, 4_725, 3_600, 3_600};  // 1,8 / 1,55 / 1,3 / 1,05 / 0,8 / 0,8 %
        for (int children = 1; children <= 6; children++) {
            SocialInsuranceResult r = calc.calculate(oneChild(MAY_2026, 450_000, null).childrenUnder25(children).build());
            assertThat(r.employeeCareCents()).as(children + " Kinder").isEqualTo(expected[children - 1]);
            assertThat(r.employerCareCents()).as(children + " Kinder AG").isEqualTo(8_100L);
        }
        assertThat(SocialInsuranceCalculator.childDiscountCount(0)).isEqualTo(0);
        assertThat(SocialInsuranceCalculator.childDiscountCount(6)).isEqualTo(4);
    }

    @Test
    void parentWithoutChildrenUnder25HasNeitherSurchargeNorDiscount() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 450_000, null).parent(true).childrenUnder25(0).build());
        assertThat(r.careEmployeeRatePercent()).isEqualByComparingTo("1.8");
    }

    @Test
    void discountsOnlyFromJuly2023() {
        SocialInsuranceResult june = calc.calculate(oneChild(YearMonth.of(2023, 6), 450_000, null).childrenUnder25(3).build());
        assertThat(june.careEmployeeRatePercent()).isEqualByComparingTo("1.525");
        assertThat(june.employeeCareCents()).isEqualTo(6_863L);
        SocialInsuranceResult july = calc.calculate(oneChild(YearMonth.of(2023, 7), 450_000, null).childrenUnder25(3).build());
        assertThat(july.careEmployeeRatePercent()).isEqualByComparingTo("1.2");
        assertThat(july.employeeCareCents()).isEqualTo(5_400L);
        assertThat(july.employerCareCents()).isEqualTo(7_650L);
    }

    @Test
    void saxonyRegularChildless() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 450_000, null).saxony(true).childlessSurcharge(true).build());
        assertBranch("PV", r.employeeCareCents(), r.employerCareCents(), 13_050, 5_850);
    }

    // ---- KV-Arten, RV/AV-Freiheit -----------------------------------------------------------------------

    @Test
    void voluntaryStatutoryLikeCompulsory() {
        SocialInsuranceResult r = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(700_000)
                .healthInsurance(HealthInsuranceInput.builder(HealthInsuranceType.VOLUNTARY_STATUTORY).build())
                .parent(true).childrenUnder25(1).build());
        assertBranch("KV", r.employeeHealthCents(), r.employerHealthCents(), 50_859, 50_859);
        assertThat(r.additionalContributionRatePercent()).isEqualByComparingTo("2.9");
    }

    @Test
    void privateInsuranceSubsidyCappedSeparately() {
        SocialInsuranceResult r = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(800_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(140_000, 25_000L, true)).build());
        assertThat(r.employerSubsidyHealthCents()).isEqualTo(50_859L);
        assertThat(r.employerSubsidyCareCents()).isEqualTo(10_463L);
        assertThat(r.employeePrivatePremiumCents()).isEqualTo(78_678L);
        SocialInsuranceResult sn = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(800_000)
                .saxony(true).healthInsurance(HealthInsuranceInput.privateInsurance(140_000, 25_000L, true)).build());
        assertThat(sn.employerSubsidyCareCents()).isEqualTo(7_556L);
    }

    @Test
    void privateInsuranceSubsidyCappedByActualEarnings() {
        SocialInsuranceResult r = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(300_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, 8_000L, true)).build());
        assertThat(r.employerSubsidyHealthCents()).isEqualTo(26_250L);
        assertThat(r.employerSubsidyCareCents()).isEqualTo(4_000L);
    }

    @Test
    void privateInsuranceWithoutSubsidy() {
        SocialInsuranceResult r = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(800_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, null, false)).build());
        assertThat(r.employerSubsidyHealthCents()).isEqualTo(0L);
        assertThat(r.employerSubsidyCareCents()).isEqualTo(0L);
        assertThat(r.employeePrivatePremiumCents()).isEqualTo(78_000L);
        assertThat(r.employerHealthCents()).isEqualTo(0L);
    }

    @Test
    void minijobWithPrivateInsuranceHasNoFlatRateHealthAndNoSubsidy() {
        SocialInsuranceResult r = calc.calculate(SocialInsuranceInput.builder().month(MAY_2026).earningsCents(50_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(30_000, 3_000L, true)).build());
        assertThat(r.employerHealthCents()).isEqualTo(0L);
        assertThat(r.employeePrivatePremiumCents()).isEqualTo(30_000L);
    }

    @Test
    void minijobPensionExemption() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 60_300, null).pensionInsured(false).build());
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 0, 9_045);
    }

    @Test
    void minijob2027FlatRateHealth() {
        SocialInsuranceResult r = calc.calculate(gkv(YearMonth.of(2027, 3), 60_000, null).build());
        assertThat(r.employmentType()).isEqualTo(EmploymentType.MINIJOB);
        assertThat(r.employerHealthCents()).isEqualTo(10_500L);
    }

    @Test
    void notInsuredInPensionAndUnemployment() {
        SocialInsuranceResult r = calc.calculate(oneChild(MAY_2026, 450_000, null)
                .pensionInsured(false).unemploymentInsured(false).build());
        assertBranch("RV", r.employeePensionCents(), r.employerPensionCents(), 0, 0);
        assertBranch("AV", r.employeeUnemploymentCents(), r.employerUnemploymentCents(), 0, 0);
        assertThat(r.employeeHealthCents()).isEqualTo(39_375L);
    }

    @Test
    void scaledMultipliesAmountsOnly() {
        SocialInsuranceResult r = calc.calculate(gkv(MAY_2026, 450_000, "2.9").childlessSurcharge(true).build()).scaled(12);
        assertThat(r.employeeHealthCents()).isEqualTo(472_500L);
        assertThat(r.careEmployeeRatePercent()).isEqualByComparingTo(new BigDecimal("2.4"));
    }

    private static void assertBranch(String branch, long employee, long employer, long expectedEmployee,
                                     long expectedEmployer) {
        assertThat(employee).as(branch + " AN").isEqualTo(expectedEmployee);
        assertThat(employer).as(branch + " AG").isEqualTo(expectedEmployer);
    }
}
