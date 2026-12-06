package de.steuernator.payroll;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.payroll.socialinsurance.SocialInsuranceResult;
import de.steuernator.taxengine.LohnsteuerEngine;
import de.steuernator.taxengine.PapNotAvailableException;

/**
 * QA: Invarianten über ein deterministisches Raster und Rechtsstandswechsel an Monats-/Jahresgrenzen.
 *
 * <p>Ergänzt die Referenzfälle: prüft keine Einzelwerte, sondern Eigenschaften, die für <b>jede</b> Eingabe gelten
 * müssen (Netto-Formel ADR 0005 Nr. 7, keine negativen Beiträge/Steuern, Lohnsteuer monoton im Brutto,
 * Kirchensteuer = abgerundet BK × Satz).
 */
class NetSalaryInvariantsTest {

    private final NetSalaryCalculator calc =
            new NetSalaryCalculator(new LohnsteuerEngine(), new HardcodedParameterRepository());

    private static final YearMonth[] MONTHS = {
        YearMonth.of(2020, 6), YearMonth.of(2021, 6), YearMonth.of(2022, 5), YearMonth.of(2022, 9),
        YearMonth.of(2022, 10), YearMonth.of(2023, 6), YearMonth.of(2025, 6), YearMonth.of(2026, 6)};

    private static List<HealthInsuranceInput> insurances() {
        List<HealthInsuranceInput> l = new ArrayList<>();
        l.add(HealthInsuranceInput.statutory(null));
        l.add(HealthInsuranceInput.statutory("3.4"));
        l.add(HealthInsuranceInput.privateInsurance(70000, 12000L, true));
        l.add(HealthInsuranceInput.privateInsurance(45000, null, false));
        return l;
    }

    @Test
    void netFormulaNonNegativityAndChurchTaxRoundingOnAGrid() {
        long[] grosses = {0, 30000, 55600, 60301, 100000, 160000, 200000, 200001, 450000, 600000, 900000, 2500000};
        int checked = 0;
        for (YearMonth ym : MONTHS) {
            for (HealthInsuranceInput h : insurances()) {
                for (int taxClass = 1; taxClass <= 6; taxClass++) {
                    for (long gross : grosses) {
                        for (FederalState state : new FederalState[] {FederalState.BY, FederalState.SN}) {
                            NetSalaryInput in = NetSalaryInput.builder().yearMonth(ym).grossCents(gross)
                                    .taxClass(taxClass).federalState(state).healthInsurance(h).churchMember(true)
                                    .childrenUnder25(taxClass == 3 ? 2 : 0)
                                    .childAllowanceFactor(taxClass == 3 ? BigDecimal.ONE : BigDecimal.ZERO)
                                    .companyCarBenefitMonthlyCents(gross > 400000 ? 50000 : 0).build();
                            NetSalaryOutput o = calc.calculate(in);
                            SocialInsuranceResult s = o.socialInsurance();
                            String label = ym + " StKl " + taxClass + " " + gross + " " + state + " " + h.type();
                            assertThat(o.netCents()).as(label + " Netto-Formel")
                                    .isEqualTo(o.taxableGrossCents() - o.taxes().totalCents() - s.employeeTotalCents());
                            assertThat(o.payoutCents()).as(label + " Auszahlung")
                                    .isEqualTo(o.netCents() - o.companyCarBenefitCents());
                            long[] nonNegative = {o.taxes().incomeTaxCents(), o.taxes().solidaritySurchargeCents(),
                                o.taxes().churchTaxCents(), s.employeeHealthCents(), s.employeeCareCents(),
                                s.employeePensionCents(), s.employeeUnemploymentCents(), s.employerHealthCents(),
                                s.employerCareCents(), s.employerPensionCents(), s.employerUnemploymentCents()};
                            for (long v : nonNegative) {
                                assertThat(v).as(label + " nicht negativ").isGreaterThanOrEqualTo(0L);
                            }
                            long expectedChurch = BigDecimal.valueOf(o.taxes().churchTaxBaseCents())
                                    .multiply(state.churchTaxRatePercent()).movePointLeft(2).longValue();
                            assertThat(o.taxes().churchTaxCents()).as(label + " KiSt").isEqualTo(expectedChurch);
                            checked++;
                        }
                    }
                }
            }
        }
        assertThat(checked).isEqualTo(MONTHS.length * 4 * 6 * 12 * 2);
    }

    @Test
    void incomeTaxIsMonotoneInGross() {
        for (YearMonth ym : MONTHS) {
            for (int taxClass = 1; taxClass <= 6; taxClass++) {
                long previous = -1;
                for (long gross = 50000; gross <= 1500000; gross += 5000) {
                    NetSalaryInput in = NetSalaryInput.builder().yearMonth(ym).grossCents(gross).taxClass(taxClass)
                            .federalState(FederalState.NW).healthInsurance(HealthInsuranceInput.statutory(null))
                            .build();
                    long tax = calc.calculate(in).taxes().incomeTaxCents();
                    assertThat(tax).as(ym + " StKl " + taxClass + " " + gross).isGreaterThanOrEqualTo(previous);
                    previous = tax;
                }
            }
        }
    }

    /** Rechtsstandswechsel: PAP-Version bzw. 422 an jeder Grenze laut PapRegistry/README. */
    @Test
    void papVersionAtEveryBoundary() {
        assertPap(2020, 12, "Lohnsteuer2020");
        assertPap(2021, 1, "Lohnsteuer2021");
        assertPap(2022, 5, "Lohnsteuer2022BisMai");
        assertPap(2022, 6, "Lohnsteuer2022AbJuni");
        assertPap(2022, 12, "Lohnsteuer2022AbJuni");
        assertPap(2023, 1, "Lohnsteuer2023BisJuni");
        assertPap(2023, 6, "Lohnsteuer2023BisJuni");
        assertMissing(2023, 7);
        assertMissing(2024, 11);
        assertMissing(2024, 12);
        assertPap(2025, 1, "Lohnsteuer2025");
        assertPap(2026, 12, "Lohnsteuer2026");
        assertMissing(2027, 1);
    }

    /** Übergangsbereich Fassung A bis 09/2022, Fassung B ab 10/2022 mit neuen Grenzen (520 €/1.600 €). */
    @Test
    void transitionFormulaAndLimitsSwitchInOctober2022() {
        NetSalaryInput sep = NetSalaryInput.builder().year(2022).month(9).grossCents(50000).taxClass(1)
                .federalState(FederalState.NW).healthInsurance(HealthInsuranceInput.statutory(null)).build();
        NetSalaryInput oct = sep.toBuilder().month(10).build();
        assertThat(calc.calculate(sep).employmentType()).isEqualTo(EmploymentType.TRANSITION_ZONE);
        assertThat(calc.calculate(oct).employmentType()).isEqualTo(EmploymentType.MINIJOB);
        NetSalaryInput sep1500 = sep.toBuilder().grossCents(150000).build();
        assertThat(calc.calculate(sep1500).employmentType()).isEqualTo(EmploymentType.REGULAR);
        assertThat(calc.calculate(sep1500.toBuilder().month(10).build()).employmentType())
                .isEqualTo(EmploymentType.TRANSITION_ZONE);
    }

    private void assertPap(int year, int month, String expected) {
        NetSalaryInput in = NetSalaryInput.builder().year(year).month(month).grossCents(300000).taxClass(1)
                .federalState(FederalState.HE).healthInsurance(HealthInsuranceInput.statutory(null)).build();
        assertThat(calc.calculate(in).papVersion()).as(year + "-" + month).isEqualTo(expected);
    }

    private void assertMissing(int year, int month) {
        NetSalaryInput in = NetSalaryInput.builder().year(year).month(month).grossCents(300000).taxClass(1)
                .federalState(FederalState.HE).healthInsurance(HealthInsuranceInput.statutory(null)).build();
        assertThatThrownBy(() -> calc.calculate(in)).as(year + "-" + month).isInstanceOf(PapNotAvailableException.class);
    }
}
