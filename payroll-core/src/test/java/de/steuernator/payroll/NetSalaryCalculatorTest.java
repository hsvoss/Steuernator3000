package de.steuernator.payroll;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.taxengine.LohnsteuerEngine;
import de.steuernator.taxengine.PapNotAvailableException;

/**
 * End-to-End-Fälle Brutto → Netto. Lohnsteuer-Erwartungen für StKl I, 4.500 €/Monat, kinderlos, Ø-ZB stammen aus
 * der unabhängig nachgerechneten Tabelle in {@code docs/architecture/tax-engine.md}; SV-Werte aus R6.
 */
class NetSalaryCalculatorTest {

    private final NetSalaryCalculator calc = new NetSalaryCalculator(new LohnsteuerEngine(),
            new HardcodedParameterRepository());

    private static NetSalaryInput.Builder base(int year, int month, long grossCents) {
        return NetSalaryInput.builder().year(year).month(month).payPeriod(PayPeriod.MONTHLY).grossCents(grossCents)
                .taxClass(1).age(30).federalState(FederalState.NW).healthInsurance(HealthInsuranceInput.statutory(null));
    }

    @Test
    void taxClassOne4500Monthly2026Childless() {
        NetSalaryOutput o = calc.calculate(base(2026, 5, 450_000).healthInsurance(HealthInsuranceInput.statutory("2.9")).build());
        assertThat(o.papVersion()).isEqualTo("Lohnsteuer2026");
        assertThat(o.employmentType()).isEqualTo(EmploymentType.REGULAR);
        assertThat(o.taxes().incomeTaxCents()).isEqualTo(65_016L);
        assertThat(o.taxes().solidaritySurchargeCents()).isEqualTo(0L);
        assertThat(o.taxes().churchTaxCents()).isEqualTo(0L);
        assertThat(o.socialInsurance().employeeHealthCents()).isEqualTo(39_375L);
        assertThat(o.socialInsurance().employeeCareCents()).isEqualTo(10_800L);
        assertThat(o.socialInsurance().employeePensionCents()).isEqualTo(41_850L);
        assertThat(o.socialInsurance().employeeUnemploymentCents()).isEqualTo(5_850L);
        assertThat(o.socialInsuranceTotalCents()).isEqualTo(97_875L);
        assertThat(o.netCents()).isEqualTo(287_109L);
        assertThat(o.payoutCents()).isEqualTo(287_109L);
        assertThat(o.employerSocialInsuranceCents()).isEqualTo(95_175L);
        assertThat(o.employerTotalCostCents()).isEqualTo(545_175L);
        assertThat(o.notices()).hasSize(0);
    }

    @Test
    void churchTaxNineAndEightPercent() {
        NetSalaryOutput nw = calc.calculate(base(2026, 5, 450_000).churchMember(true).build());
        assertThat(nw.taxes().churchTaxBaseCents()).isEqualTo(65_016L);
        assertThat(nw.taxes().churchTaxCents()).isEqualTo(5_851L);
        assertThat(nw.taxes().churchTaxRatePercent()).isEqualByComparingTo("9");
        assertThat(nw.netCents()).isEqualTo(287_109L - 5_851L);
        NetSalaryOutput by = calc.calculate(base(2026, 5, 450_000).churchMember(true).federalState(FederalState.BY).build());
        assertThat(by.taxes().churchTaxCents()).isEqualTo(5_201L);
    }

    @Test
    void incomeTaxMatchesReferenceTableForEveryAvailablePap() {
        // Zeitraum, PAP-Version, LSTLZZ, SOLZLZZ (tax-engine.md, Verifikationstabelle)
        Object[][] rows = {
            {2020, 5, "Lohnsteuer2020", 82_033L, 4_511L},
            {2021, 5, "Lohnsteuer2021", 80_191L, 0L},
            {2022, 3, "Lohnsteuer2022BisMai", 78_641L, 0L},
            {2022, 8, "Lohnsteuer2022AbJuni", 77_475L, 0L},
            {2023, 3, "Lohnsteuer2023BisJuni", 72_216L, 0L},
            {2025, 5, "Lohnsteuer2025", 66_275L, 0L},
            {2026, 5, "Lohnsteuer2026", 65_016L, 0L},
        };
        for (Object[] r : rows) {
            NetSalaryOutput o = calc.calculate(base((Integer) r[0], (Integer) r[1], 450_000).build());
            String l = r[0] + "-" + r[1];
            assertThat(o.papVersion()).as(l).isEqualTo(r[2]);
            assertThat(o.taxes().incomeTaxCents()).as(l + " LSt").isEqualTo(r[3]);
            assertThat(o.taxes().solidaritySurchargeCents()).as(l + " SolZ").isEqualTo(r[4]);
        }
    }

    @Test
    void yearlyUsesAnnualTaxAndTwelveTimesMonthlySocialInsurance() {
        NetSalaryOutput o = calc.calculate(base(2026, 5, 5_400_000).payPeriod(PayPeriod.YEARLY).build());
        assertThat(o.taxes().incomeTaxCents()).isEqualTo(780_200L);
        assertThat(o.socialInsuranceTotalCents()).isEqualTo(97_875L * 12);
        assertThat(o.netCents()).isEqualTo(5_400_000L - 780_200L - 97_875L * 12);
        assertThat(o.notices()).hasSize(0);
    }

    @Test
    void yearlyInYearWithMidyearChangeGetsNotice() {
        NetSalaryOutput o = calc.calculate(base(2022, 12, 5_400_000).payPeriod(PayPeriod.YEARLY).build());
        assertThat(codes(o)).contains(Notice.YEARLY_WITH_MIDYEAR_CHANGE);
        NetSalaryOutput o21 = calc.calculate(base(2021, 12, 5_400_000).payPeriod(PayPeriod.YEARLY).build());
        assertThat(codes(o21).contains(Notice.YEARLY_WITH_MIDYEAR_CHANGE)).isFalse();
    }

    @Test
    void companyCarBenefitIncreasesTaxableGrossButIsNotPaidOut() {
        NetSalaryOutput o = calc.calculate(base(2026, 5, 400_000).companyCarBenefitMonthlyCents(50_000).build());
        assertThat(o.grossCents()).isEqualTo(400_000L);
        assertThat(o.taxableGrossCents()).isEqualTo(450_000L);
        assertThat(o.taxes().incomeTaxCents()).isEqualTo(65_016L);
        assertThat(o.netCents()).isEqualTo(287_109L);
        assertThat(o.payoutCents()).isEqualTo(237_109L);
    }

    @Test
    void minijobHasNoIncomeTaxAndEmployerFlatRates() {
        NetSalaryOutput o = calc.calculate(base(2026, 5, 60_300).build());
        assertThat(o.employmentType()).isEqualTo(EmploymentType.MINIJOB);
        assertThat(o.taxes().totalCents()).isEqualTo(0L);
        assertThat(o.netCents()).isEqualTo(58_129L);
        assertThat(o.socialInsurance().employerFlatRateTaxCents()).isEqualTo(1_206L);
        assertThat(o.employerTotalCostCents()).isEqualTo(60_300L + 7_839L + 9_045L + 1_206L);
        assertThat(codes(o)).contains(Notice.MINIJOB);
        assertThat(o.papVersion()).isEqualTo("Lohnsteuer2026");
    }

    @Test
    void transitionZoneNotice() {
        NetSalaryOutput o = calc.calculate(base(2026, 5, 100_000).build());
        assertThat(o.employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(codes(o)).contains(Notice.TRANSITION_ZONE);
    }

    @Test
    void missingPapIsReportedForEveryEmploymentType() {
        assertThatThrownBy(() -> calc.calculate(base(2024, 3, 450_000).build()))
                .isInstanceOf(PapNotAvailableException.class).hasMessageContaining("Lohnsteuer2024");
        assertThatThrownBy(() -> calc.calculate(base(2024, 3, 30_000).build()))
                .isInstanceOf(PapNotAvailableException.class);
        assertThatThrownBy(() -> calc.calculate(base(2023, 7, 450_000).build()))
                .isInstanceOf(PapNotAvailableException.class).hasMessageContaining("Lohnsteuer2023AbJuli");
        assertThatThrownBy(() -> calc.calculate(base(2027, 1, 450_000).build()))
                .isInstanceOf(PapNotAvailableException.class).hasMessageContaining("Lohnsteuer2027");
    }

    @Test
    void privateInsurance2026() {
        NetSalaryOutput o = calc.calculate(base(2026, 5, 800_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, 8_000L, true)).build());
        assertThat(o.socialInsurance().employeePrivatePremiumCents()).isEqualTo(39_000L);
        assertThat(o.socialInsuranceTotalCents()).isEqualTo(74_400L + 10_400L + 39_000L);
        assertThat(o.socialInsurance().employerHealthCents()).isEqualTo(35_000L);
        assertThat(o.socialInsurance().employerCareCents()).isEqualTo(4_000L);
        assertThat(o.netCents()).isEqualTo(800_000L - o.taxes().totalCents() - 123_800L);
        assertThat(codes(o)).contains(Notice.PKV_SELF_PAYER);
        assertThat(codes(o).contains(Notice.PKV_BELOW_JAEG)).isFalse();
        NetSalaryOutput low = calc.calculate(base(2026, 5, 300_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, 8_000L, true)).build());
        assertThat(codes(low)).contains(Notice.PKV_BELOW_JAEG);
    }

    @Test
    void noticesForImpliedParentAndBerlin() {
        NetSalaryOutput o = calc.calculate(base(2023, 3, 450_000).federalState(FederalState.BE).childrenUnder25(1)
                .childAllowanceFactor(new BigDecimal("0.5")).build());
        assertThat(codes(o)).contains(Notice.PARENT_IMPLIED, Notice.LEGAL_AREA_ASSUMED);
        assertThat(o.socialInsurance().employeeCareCents()).isEqualTo(6_863L);
    }

    @Test
    void validationErrors() {
        assertThatThrownBy(() -> calc.calculate(base(2026, 5, 450_000).factor(new BigDecimal("0.9")).build()))
                .isInstanceOf(InvalidInputException.class).hasMessageContaining("factor");
        assertThatThrownBy(() -> calc.calculate(base(2026, 5, 450_000)
                .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, null, true)).build()))
                .isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("healthInsurance.privateMonthlyCarePremiumCents");
        assertThatThrownBy(() -> calc.calculate(base(2026, 5, 450_000).childAllowanceFactor(new BigDecimal("0.3")).build()))
                .isInstanceOf(InvalidInputException.class).hasMessageContaining("childAllowanceFactor");
        assertThatThrownBy(() -> calc.calculate(base(2019, 5, 450_000).build()))
                .isInstanceOf(InvalidInputException.class).hasMessageContaining("year");
        // Faktor bei Steuerklasse IV ist zulässig
        NetSalaryOutput iv = calc.calculate(base(2026, 5, 450_000).taxClass(4).factor(new BigDecimal("0.912")).build());
        NetSalaryOutput ivNoFactor = calc.calculate(base(2026, 5, 450_000).taxClass(4).build());
        assertThat(iv.taxes().incomeTaxCents() < ivNoFactor.taxes().incomeTaxCents()).isTrue();
    }

    @Test
    void curveReturnsMonthlyValuesPerYearlyGross() {
        NetSalaryCurve c = calc.curve(base(2026, 5, 0).build(), 0, 13_000_000, 100_000);
        assertThat(c.papVersion()).isEqualTo("Lohnsteuer2026");
        assertThat(c.points()).hasSize(131);
        NetSalaryCurve.Point p54 = c.points().get(54);
        assertThat(p54.yearlyGrossCents()).isEqualTo(5_400_000L);
        assertThat(p54.monthly().grossCents()).isEqualTo(450_000L);
        assertThat(p54.monthly().netCents()).isEqualTo(287_109L);
        assertThat(c.points().get(0).monthly().netCents()).isEqualTo(0L);
        assertThat(c.points().get(7).monthly().employmentType()).isEqualTo(EmploymentType.MINIJOB);
    }

    @Test
    void curveValidationAndPapAvailability() {
        assertThat(calc.curve(base(2026, 5, 0).build(), 0, 9_990_000, 10_000).points()).hasSize(1000);
        assertThatThrownBy(() -> calc.curve(base(2026, 5, 0).build(), 0, 10_000_000, 10_000))
                .isInstanceOf(InvalidInputException.class).hasMessageContaining("stepYearlyGrossCents");
        assertThatThrownBy(() -> calc.curve(base(2026, 5, 0).build(), 200_000, 100_000, 10_000))
                .isInstanceOf(InvalidInputException.class).hasMessageContaining("toYearlyGrossCents");
        assertThatThrownBy(() -> calc.curve(base(2026, 5, 0).taxClass(1).factor(BigDecimal.ONE).build(), 0, 100_000, 10_000))
                .isInstanceOf(InvalidInputException.class).hasMessageContaining("baseRequest.factor");
        assertThatThrownBy(() -> calc.curve(base(2024, 3, 0).build(), 0, 100_000, 10_000))
                .isInstanceOf(PapNotAvailableException.class);
    }

    private static List<String> codes(NetSalaryOutput o) {
        List<String> codes = new ArrayList<>();
        for (Notice n : o.notices()) {
            codes.add(n.code());
        }
        return codes;
    }
}
