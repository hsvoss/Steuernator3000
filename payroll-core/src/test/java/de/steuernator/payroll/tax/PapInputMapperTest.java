package de.steuernator.payroll.tax;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.steuernator.payroll.FederalState;
import de.steuernator.payroll.HealthInsuranceInput;
import de.steuernator.payroll.NetSalaryInput;
import de.steuernator.payroll.PayPeriod;
import de.steuernator.payroll.PersonalAttributes;
import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.payroll.socialinsurance.SocialInsuranceCalculator;
import de.steuernator.payroll.socialinsurance.SocialInsuranceInput;
import de.steuernator.payroll.socialinsurance.SocialInsuranceResult;
import de.steuernator.taxengine.LohnsteuerEngine;

/** PAP-Belegung je Version ({@code docs/domain/pap-eingabeparameter.md}). */
class PapInputMapperTest {

    private final PapInputMapper mapper = new PapInputMapper();
    private final SocialInsuranceCalculator si = new SocialInsuranceCalculator(new HardcodedParameterRepository());

    private static NetSalaryInput.Builder base(int year, int month) {
        return NetSalaryInput.builder().year(year).month(month).grossCents(450_000).taxClass(1)
                .federalState(FederalState.NW).healthInsurance(HealthInsuranceInput.statutory(null));
    }

    private Map<String, Object> map(NetSalaryInput in) {
        PersonalAttributes p = PersonalAttributes.resolve(in);
        SocialInsuranceResult r = si.calculate(SocialInsuranceInput.builder().month(in.yearMonth())
                .earningsCents(in.grossCents()).healthInsurance(in.healthInsurance()).saxony(in.federalState().isSaxony())
                .childlessSurcharge(p.childlessSurcharge()).parent(p.parent()).childrenUnder25(in.childrenUnder25())
                .eastLegalArea(p.eastLegalArea()).pensionInsured(in.pensionInsured())
                .unemploymentInsured(in.unemploymentInsured()).build());
        return mapper.map(in, p, r, in.grossCents());
    }

    private static void assertNum(Map<String, Object> m, String name, String expected) {
        assertThat(new BigDecimal(String.valueOf(m.get(name)))).as(name).isEqualByComparingTo(expected);
    }

    @Test
    void example2026FromDocumentation() {
        Map<String, Object> m = map(base(2026, 5).churchMember(true).build());
        assertNum(m, "LZZ", "2");
        assertNum(m, "RE4", "450000");
        assertNum(m, "STKL", "1");
        assertNum(m, "ZKF", "0");
        assertNum(m, "af", "0");
        assertNum(m, "f", "1.0");
        assertNum(m, "R", "1");
        assertNum(m, "ALTER1", "0");
        assertNum(m, "AJAHR", "0");
        assertNum(m, "KRV", "0");
        assertNum(m, "ALV", "0");
        assertNum(m, "PKV", "0");
        assertNum(m, "PKPV", "0");
        assertNum(m, "PKPVAGZ", "0");
        assertNum(m, "KVZ", "2.9");
        assertNum(m, "PVS", "0");
        assertNum(m, "PVZ", "1");
        assertNum(m, "PVA", "0");
        assertNum(m, "LZZFREIB", "0");
        assertNum(m, "JFREIB", "0");
    }

    @Test
    void pensionFlagMeaningChangesIn2025() {
        assertNum(map(base(2021, 6).federalState(FederalState.TH).build()), "KRV", "1");
        assertNum(map(base(2021, 6).build()), "KRV", "0");
        assertNum(map(base(2021, 6).pensionInsured(false).build()), "KRV", "2");
        assertNum(map(base(2025, 6).federalState(FederalState.TH).build()), "KRV", "0");
        assertNum(map(base(2025, 6).pensionInsured(false).build()), "KRV", "1");
    }

    @Test
    void privateInsuranceFlagsPerYear() {
        HealthInsuranceInput pkv = HealthInsuranceInput.privateInsurance(78_000, 8_000L, true);
        Map<String, Object> m25 = map(base(2025, 5).grossCents(800_000).healthInsurance(pkv).build());
        assertNum(m25, "PKV", "2");
        assertNum(m25, "PKPV", "78000");
        assertNum(m25, "PKPVAGZ", "0");
        assertNum(m25, "KVZ", "0");
        assertNum(map(base(2025, 5).healthInsurance(HealthInsuranceInput.privateInsurance(78_000, null, false)).build()),
                "PKV", "1");
        Map<String, Object> m26 = map(base(2026, 5).grossCents(800_000).healthInsurance(pkv).build());
        assertNum(m26, "PKV", "1");
        assertNum(m26, "PKPVAGZ", "39000");
    }

    @Test
    void unemploymentFlagOnlyFrom2026() {
        assertNum(map(base(2026, 5).unemploymentInsured(false).build()), "ALV", "1");
        assertNum(map(base(2025, 5).unemploymentInsured(false).build()), "ALV", "0");
    }

    @Test
    void careFlags() {
        assertNum(map(base(2026, 5).federalState(FederalState.SN).build()), "PVS", "1");
        Map<String, Object> kids = map(base(2026, 5).parent(true).childrenUnder25(4).build());
        assertNum(kids, "PVZ", "0");
        assertNum(kids, "PVA", "3");
        assertNum(map(base(2026, 5).parent(true).childrenUnder25(9).build()), "PVA", "4");
        assertNum(map(base(2023, 6).parent(true).childrenUnder25(3).build()), "PVA", "0");
        assertNum(map(base(2023, 7).parent(true).childrenUnder25(3).build()), "PVA", "2");
    }

    @Test
    void taxCharacteristics() {
        Map<String, Object> factor = map(base(2026, 5).taxClass(4).factor(new BigDecimal("0.912")).build());
        assertNum(factor, "af", "1");
        assertNum(factor, "f", "0.912");
        Map<String, Object> stkl5 = map(base(2026, 5).taxClass(5).childAllowanceFactor(new BigDecimal("1.5")).build());
        assertNum(stkl5, "ZKF", "0");
        assertNum(map(base(2026, 5).taxClass(3).childAllowanceFactor(new BigDecimal("2")).build()), "ZKF", "2.0");
        Map<String, Object> old = map(base(2026, 5).birthYear(1960).build());
        assertNum(old, "ALTER1", "1");
        assertNum(old, "AJAHR", "2025");
        assertNum(map(base(2026, 5).annualTaxAllowanceCents(100_001).build()), "LZZFREIB", "8334");
        Map<String, Object> yearly = map(base(2026, 5).payPeriod(PayPeriod.YEARLY).annualTaxAllowanceCents(100_001).build());
        assertNum(yearly, "LZZ", "1");
        assertNum(yearly, "LZZFREIB", "100001");
        assertNum(yearly, "JFREIB", "100001");
    }

    @Test
    void everyAvailablePapAcceptsTheMappedInputSet() {
        LohnsteuerEngine engine = new LohnsteuerEngine();
        String[] months = {"2020-05", "2021-05", "2022-05", "2022-06", "2023-05", "2025-05", "2026-05"};
        for (String ym : months) {
            YearMonth period = YearMonth.parse(ym);
            NetSalaryInput in = base(period.getYear(), period.getMonthValue()).churchMember(true).build();
            assertThat(engine.calculate(period, map(in)).incomeTaxCents()).as(ym).isGreaterThan(0L);
            NetSalaryInput pkv = base(period.getYear(), period.getMonthValue()).grossCents(800_000)
                    .healthInsurance(HealthInsuranceInput.privateInsurance(78_000, 8_000L, true)).build();
            assertThat(engine.calculate(period, map(pkv)).incomeTaxCents()).as(ym + " PKV").isGreaterThan(0L);
        }
    }
}
