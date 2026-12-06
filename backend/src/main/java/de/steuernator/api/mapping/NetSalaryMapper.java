package de.steuernator.api.mapping;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import de.steuernator.api.generated.model.AppliedRates;
import de.steuernator.api.generated.model.CurvePoint;
import de.steuernator.api.generated.model.CurvePointAmounts;
import de.steuernator.api.generated.model.EmployerCosts;
import de.steuernator.api.generated.model.HealthInsurance;
import de.steuernator.api.generated.model.NetSalaryCurve;
import de.steuernator.api.generated.model.NetSalaryRequest;
import de.steuernator.api.generated.model.NetSalaryResult;
import de.steuernator.api.generated.model.Notice;
import de.steuernator.api.generated.model.PayPeriod;
import de.steuernator.api.generated.model.SocialInsuranceBreakdown;
import de.steuernator.api.generated.model.TaxBreakdown;
import de.steuernator.payroll.EmploymentType;
import de.steuernator.payroll.FederalState;
import de.steuernator.payroll.HealthInsuranceInput;
import de.steuernator.payroll.HealthInsuranceType;
import de.steuernator.payroll.NetSalaryInput;
import de.steuernator.payroll.NetSalaryOutput;
import de.steuernator.payroll.PensionLegalArea;
import de.steuernator.payroll.socialinsurance.SocialInsuranceResult;

/**
 * Handgeschriebenes Mapping zwischen den generierten API-Modellen und der Domäne von {@code payroll-core}.
 *
 * <p>Fehlende optionale Felder erhalten die Standardwerte der Spec (Monat 12, Alter 30 im Kern, Flags laut
 * {@code default}). Prozentwerte werden über {@link BigDecimal#valueOf(double)} übernommen (kanonische
 * Dezimaldarstellung, {@code 2.9 → 2.9}); Geld bleibt {@code long} Cent.
 */
@Component
public class NetSalaryMapper {

    static final int DEFAULT_MONTH = 12;

    // ---- Request → Domäne -----------------------------------------------------------------------------

    public NetSalaryInput toDomain(NetSalaryRequest r) {
        return NetSalaryInput.builder()
                .year(r.getYear())
                .month(r.getMonth() != null ? r.getMonth() : DEFAULT_MONTH)
                .payPeriod(r.getPayPeriod() == PayPeriod.YEARLY ? de.steuernator.payroll.PayPeriod.YEARLY
                        : de.steuernator.payroll.PayPeriod.MONTHLY)
                .grossCents(r.getGrossCents())
                .companyCarBenefitMonthlyCents(orZero(r.getCompanyCarBenefitMonthlyCents()))
                .taxClass(r.getTaxClass())
                .factor(decimal(r.getFactor()))
                .childAllowanceFactor(r.getChildAllowanceFactor() == null ? BigDecimal.ZERO
                        : decimal(r.getChildAllowanceFactor()))
                .childrenUnder25(r.getChildrenUnder25() == null ? 0 : r.getChildrenUnder25())
                .parent(Boolean.TRUE.equals(r.getParent()))
                .birthYear(r.getBirthYear())
                .birthMonth(r.getBirthMonth())
                .age(r.getAge())
                .pensionLegalArea(r.getPensionLegalArea() == null ? null
                        : PensionLegalArea.valueOf(r.getPensionLegalArea().getValue()))
                .churchMember(Boolean.TRUE.equals(r.getChurchMember()))
                .federalState(FederalState.valueOf(r.getFederalState().getValue()))
                .healthInsurance(toDomain(r.getHealthInsurance()))
                .pensionInsured(!Boolean.FALSE.equals(r.getPensionInsured()))
                .unemploymentInsured(!Boolean.FALSE.equals(r.getUnemploymentInsured()))
                .annualTaxAllowanceCents(orZero(r.getAnnualTaxAllowanceCents()))
                .build();
    }

    public HealthInsuranceInput toDomain(HealthInsurance h) {
        return HealthInsuranceInput.builder(HealthInsuranceType.valueOf(h.getType().getValue()))
                .additionalContributionRatePercent(decimal(h.getAdditionalContributionRatePercent()))
                .privateMonthlyPremiumCents(h.getPrivateMonthlyPremiumCents())
                .privateMonthlyCarePremiumCents(h.getPrivateMonthlyCarePremiumCents())
                .employerSubsidy(!Boolean.FALSE.equals(h.getEmployerSubsidy()))
                .build();
    }

    // ---- Domäne → Response ----------------------------------------------------------------------------

    public NetSalaryResult toDto(NetSalaryOutput o) {
        SocialInsuranceResult si = o.socialInsurance();
        NetSalaryResult r = new NetSalaryResult()
                .year(o.year())
                .month(o.month())
                .payPeriod(o.payPeriod() == de.steuernator.payroll.PayPeriod.YEARLY ? PayPeriod.YEARLY : PayPeriod.MONTHLY)
                .grossCents(o.grossCents())
                .taxableGrossCents(o.taxableGrossCents())
                .taxes(new TaxBreakdown()
                        .incomeTaxCents(o.taxes().incomeTaxCents())
                        .solidaritySurchargeCents(o.taxes().solidaritySurchargeCents())
                        .churchTaxCents(o.taxes().churchTaxCents())
                        .churchTaxRatePercent(dbl(o.taxes().churchTaxRatePercent()))
                        .churchTaxBaseCents(o.taxes().churchTaxBaseCents())
                        .totalCents(o.taxes().totalCents()))
                .socialInsurance(new SocialInsuranceBreakdown()
                        .healthCents(si.employeeHealthCents())
                        .careCents(si.employeeCareCents())
                        .privatePremiumCents(si.employeePrivatePremiumCents())
                        .pensionCents(si.employeePensionCents())
                        .unemploymentCents(si.employeeUnemploymentCents())
                        .totalCents(si.employeeTotalCents()))
                .netCents(o.netCents())
                .payoutCents(o.payoutCents())
                .employer(new EmployerCosts()
                        .employerSubsidyHealthCents(si.employerSubsidyHealthCents())
                        .employerSubsidyCareCents(si.employerSubsidyCareCents())
                        .flatRateTaxCents(si.employerFlatRateTaxCents())
                        .healthCents(si.employerHealthCents())
                        .careCents(si.employerCareCents())
                        .pensionCents(si.employerPensionCents())
                        .unemploymentCents(si.employerUnemploymentCents())
                        .socialInsuranceCents(o.employerSocialInsuranceCents())
                        .totalCostCents(o.employerTotalCostCents()))
                .appliedRates(new AppliedRates()
                        .healthEmployeeRatePercent(dbl(si.healthEmployeeRatePercent()))
                        .careEmployeeRatePercent(dbl(si.careEmployeeRatePercent()))
                        .pensionEmployeeRatePercent(dbl(si.pensionEmployeeRatePercent()))
                        .unemploymentEmployeeRatePercent(dbl(si.unemploymentEmployeeRatePercent()))
                        .healthCareAssessmentBaseCents(si.healthCareAssessmentBaseCents())
                        .pensionUnemploymentAssessmentBaseCents(si.pensionUnemploymentAssessmentBaseCents())
                        .employmentType(AppliedRates.EmploymentTypeEnum.fromValue(si.employmentType().name())))
                .papVersion(o.papVersion());
        for (de.steuernator.payroll.Notice n : o.notices()) {
            r.addNoticesItem(new Notice(n.code(), n.message()));
        }
        return r;
    }

    public NetSalaryCurve toDto(de.steuernator.payroll.NetSalaryCurve curve) {
        NetSalaryCurve dto = new NetSalaryCurve().papVersion(curve.papVersion());
        for (de.steuernator.payroll.NetSalaryCurve.Point p : curve.points()) {
            dto.addPointsItem(new CurvePoint().yearlyGrossCents(p.yearlyGrossCents()).monthly(toAmounts(p.monthly())));
        }
        return dto;
    }

    CurvePointAmounts toAmounts(NetSalaryOutput o) {
        SocialInsuranceResult si = o.socialInsurance();
        return new CurvePointAmounts()
                .grossCents(o.grossCents())
                .netCents(o.netCents())
                .payoutCents(o.payoutCents())
                .privatePremiumCents(si.employeePrivatePremiumCents())
                .employmentType(employmentType(si.employmentType()))
                .incomeTaxCents(o.taxes().incomeTaxCents())
                .solidaritySurchargeCents(o.taxes().solidaritySurchargeCents())
                .churchTaxCents(o.taxes().churchTaxCents())
                .healthCents(si.employeeHealthCents())
                .careCents(si.employeeCareCents())
                .pensionCents(si.employeePensionCents())
                .unemploymentCents(si.employeeUnemploymentCents());
    }

    private static CurvePointAmounts.EmploymentTypeEnum employmentType(EmploymentType t) {
        return CurvePointAmounts.EmploymentTypeEnum.fromValue(t.name());
    }

    // ---- Hilfen ---------------------------------------------------------------------------------------

    static BigDecimal decimal(Double d) {
        return d == null ? null : BigDecimal.valueOf(d);
    }

    static Double dbl(BigDecimal d) {
        return d == null ? null : d.doubleValue();
    }

    private static long orZero(Long v) {
        return v == null ? 0L : v;
    }
}
