package de.steuernator.api.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import de.steuernator.api.generated.model.AppliedRates;
import de.steuernator.api.generated.model.CurvePointAmounts;
import de.steuernator.api.generated.model.FederalState;
import de.steuernator.api.generated.model.HealthInsurance;
import de.steuernator.api.generated.model.HealthInsuranceType;
import de.steuernator.api.generated.model.NetSalaryCurve;
import de.steuernator.api.generated.model.NetSalaryRequest;
import de.steuernator.api.generated.model.NetSalaryResult;
import de.steuernator.api.generated.model.PayPeriod;
import de.steuernator.payroll.NetSalaryCalculator;
import de.steuernator.payroll.NetSalaryInput;
import de.steuernator.payroll.PensionLegalArea;
import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.taxengine.LohnsteuerEngine;

class NetSalaryMapperTest {

    private final NetSalaryMapper mapper = new NetSalaryMapper();
    private final NetSalaryCalculator calculator = new NetSalaryCalculator(new LohnsteuerEngine(),
            new HardcodedParameterRepository());

    static NetSalaryRequest request() {
        return new NetSalaryRequest(2026, PayPeriod.MONTHLY, 450_000L, 1, FederalState.NW,
                new HealthInsurance(HealthInsuranceType.STATUTORY).additionalContributionRatePercent(2.9))
                .month(5);
    }

    @Test
    void requestDefaultsFollowTheSpec() {
        NetSalaryRequest r = new NetSalaryRequest(2026, PayPeriod.MONTHLY, 450_000L, 1, FederalState.NW,
                new HealthInsurance(HealthInsuranceType.STATUTORY));
        NetSalaryInput in = mapper.toDomain(r);
        assertThat(in.month()).isEqualTo(12);
        assertThat(in.companyCarBenefitMonthlyCents()).isEqualTo(0L);
        assertThat(in.childAllowanceFactor()).isEqualByComparingTo("0");
        assertThat(in.parent()).isFalse();
        assertThat(in.churchMember()).isFalse();
        assertThat(in.pensionInsured()).isTrue();
        assertThat(in.unemploymentInsured()).isTrue();
        assertThat(in.age()).isNull();
        assertThat(in.healthInsurance().additionalContributionRatePercent()).isNull();
        assertThat(in.healthInsurance().employerSubsidy()).isTrue();
    }

    @Test
    void requestFieldsAreMappedExactly() {
        NetSalaryRequest r = request().payPeriod(PayPeriod.YEARLY).taxClass(4).factor(0.912).childAllowanceFactor(1.5)
                .childrenUnder25(2).parent(true).birthYear(1980).birthMonth(7).age(40)
                .pensionLegalArea(NetSalaryRequest.PensionLegalAreaEnum.EAST).churchMember(true)
                .federalState(FederalState.SN).pensionInsured(false).unemploymentInsured(false)
                .annualTaxAllowanceCents(120_000L).companyCarBenefitMonthlyCents(30_000L)
                .healthInsurance(new HealthInsurance(HealthInsuranceType.PRIVATE).privateMonthlyPremiumCents(78_000L)
                        .privateMonthlyCarePremiumCents(8_000L).employerSubsidy(false));
        NetSalaryInput in = mapper.toDomain(r);
        assertThat(in.payPeriod()).isEqualTo(de.steuernator.payroll.PayPeriod.YEARLY);
        assertThat(in.factor()).isEqualByComparingTo("0.912");
        assertThat(in.childAllowanceFactor()).isEqualByComparingTo("1.5");
        assertThat(in.childrenUnder25()).isEqualTo(2);
        assertThat(in.birthYear()).isEqualTo(1980);
        assertThat(in.birthMonth()).isEqualTo(7);
        assertThat(in.age()).isEqualTo(40);
        assertThat(in.pensionLegalArea()).isEqualTo(PensionLegalArea.EAST);
        assertThat(in.federalState()).isEqualTo(de.steuernator.payroll.FederalState.SN);
        assertThat(in.pensionInsured()).isFalse();
        assertThat(in.unemploymentInsured()).isFalse();
        assertThat(in.annualTaxAllowanceCents()).isEqualTo(120_000L);
        assertThat(in.companyCarBenefitMonthlyCents()).isEqualTo(30_000L);
        assertThat(in.healthInsurance().type()).isEqualTo(de.steuernator.payroll.HealthInsuranceType.PRIVATE);
        assertThat(in.healthInsurance().privateMonthlyPremiumCents()).isEqualTo(78_000L);
        assertThat(in.healthInsurance().privateMonthlyCarePremiumCents()).isEqualTo(8_000L);
        assertThat(in.healthInsurance().employerSubsidy()).isFalse();
    }

    @Test
    void percentagesKeepTheirDecimalRepresentation() {
        assertThat(NetSalaryMapper.decimal(2.9)).isEqualTo(new BigDecimal("2.9"));
        assertThat(NetSalaryMapper.decimal(null)).isNull();
        assertThat(NetSalaryMapper.dbl(new BigDecimal("8.75"))).isEqualTo(8.75);
    }

    @Test
    void resultIsMappedWithAllFields() {
        NetSalaryResult r = mapper.toDto(calculator.calculate(mapper.toDomain(request())));
        assertThat(r.getYear()).isEqualTo(2026);
        assertThat(r.getMonth()).isEqualTo(5);
        assertThat(r.getPayPeriod()).isEqualTo(PayPeriod.MONTHLY);
        assertThat(r.getGrossCents()).isEqualTo(450_000L);
        assertThat(r.getTaxableGrossCents()).isEqualTo(450_000L);
        assertThat(r.getTaxes().getIncomeTaxCents()).isEqualTo(65_016L);
        assertThat(r.getTaxes().getTotalCents()).isEqualTo(65_016L);
        assertThat(r.getTaxes().getChurchTaxRatePercent()).isNull();
        assertThat(r.getSocialInsurance().getHealthCents()).isEqualTo(39_375L);
        assertThat(r.getSocialInsurance().getCareCents()).isEqualTo(10_800L);
        assertThat(r.getSocialInsurance().getPensionCents()).isEqualTo(41_850L);
        assertThat(r.getSocialInsurance().getUnemploymentCents()).isEqualTo(5_850L);
        assertThat(r.getSocialInsurance().getPrivatePremiumCents()).isNull();
        assertThat(r.getSocialInsurance().getTotalCents()).isEqualTo(97_875L);
        assertThat(r.getNetCents()).isEqualTo(287_109L);
        assertThat(r.getPayoutCents()).isEqualTo(287_109L);
        assertThat(r.getEmployer().getCareCents()).isEqualTo(8_100L);
        assertThat(r.getEmployer().getSocialInsuranceCents()).isEqualTo(95_175L);
        assertThat(r.getEmployer().getTotalCostCents()).isEqualTo(545_175L);
        assertThat(r.getEmployer().getFlatRateTaxCents()).isNull();
        assertThat(r.getAppliedRates().getHealthEmployeeRatePercent()).isEqualTo(8.75);
        assertThat(r.getAppliedRates().getCareEmployeeRatePercent()).isEqualTo(2.4);
        assertThat(r.getAppliedRates().getPensionEmployeeRatePercent()).isEqualTo(9.3);
        assertThat(r.getAppliedRates().getUnemploymentEmployeeRatePercent()).isEqualTo(1.3);
        assertThat(r.getAppliedRates().getHealthCareAssessmentBaseCents()).isEqualTo(450_000L);
        assertThat(r.getAppliedRates().getEmploymentType()).isEqualTo(AppliedRates.EmploymentTypeEnum.REGULAR);
        assertThat(r.getPapVersion()).isEqualTo("Lohnsteuer2026");
        assertThat(r.getNotices()).isEmpty();
    }

    @Test
    void minijobAndPrivateInsuranceFields() {
        NetSalaryResult mini = mapper.toDto(calculator.calculate(mapper.toDomain(request().grossCents(60_300L))));
        assertThat(mini.getEmployer().getFlatRateTaxCents()).isEqualTo(1_206L);
        assertThat(mini.getAppliedRates().getEmploymentType()).isEqualTo(AppliedRates.EmploymentTypeEnum.MINIJOB);
        assertThat(mini.getNotices().get(0).getCode()).isEqualTo("MINIJOB");

        NetSalaryResult pkv = mapper.toDto(calculator.calculate(mapper.toDomain(request().grossCents(800_000L)
                .healthInsurance(new HealthInsurance(HealthInsuranceType.PRIVATE).privateMonthlyPremiumCents(78_000L)
                        .privateMonthlyCarePremiumCents(8_000L)))));
        assertThat(pkv.getSocialInsurance().getPrivatePremiumCents()).isEqualTo(39_000L);
        assertThat(pkv.getSocialInsurance().getHealthCents()).isEqualTo(0L);
        assertThat(pkv.getEmployer().getEmployerSubsidyHealthCents()).isEqualTo(35_000L);
        assertThat(pkv.getEmployer().getEmployerSubsidyCareCents()).isEqualTo(4_000L);
        assertThat(pkv.getAppliedRates().getHealthEmployeeRatePercent()).isNull();
    }

    @Test
    void curveIsMappedToMonthlyAmounts() {
        NetSalaryCurve c = mapper.toDto(calculator.curve(mapper.toDomain(request()), 5_400_000L, 5_400_000L, 10_000L));
        assertThat(c.getPapVersion()).isEqualTo("Lohnsteuer2026");
        assertThat(c.getPoints()).hasSize(1);
        CurvePointAmounts m = c.getPoints().get(0).getMonthly();
        assertThat(c.getPoints().get(0).getYearlyGrossCents()).isEqualTo(5_400_000L);
        assertThat(m.getGrossCents()).isEqualTo(450_000L);
        assertThat(m.getNetCents()).isEqualTo(287_109L);
        assertThat(m.getPayoutCents()).isEqualTo(287_109L);
        assertThat(m.getIncomeTaxCents()).isEqualTo(65_016L);
        assertThat(m.getCareCents()).isEqualTo(10_800L);
        assertThat(m.getEmploymentType()).isEqualTo(CurvePointAmounts.EmploymentTypeEnum.REGULAR);
    }
}
