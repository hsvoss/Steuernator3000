package de.steuernator.api.mapping;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import de.steuernator.api.generated.model.PapVersionInfo;
import de.steuernator.api.generated.model.YearInfo;
import de.steuernator.api.generated.model.YearParameters;
import de.steuernator.payroll.parameters.SocialInsuranceParameters;
import de.steuernator.taxengine.PapVersion;

/** Mapping für die Metadaten-Endpunkte ({@code /api/v1/years}, {@code /api/v1/years/{year}/parameters}). */
@Component
public class MetadataMapper {

    /**
     * Jahresübersicht: PAP-Versionen, die das Jahr berühren (Monate auf das Jahr begrenzt), Status
     * AVAILABLE/PARTIAL/UNAVAILABLE und ob Rechengrößen des Jahres vorläufig sind.
     */
    public YearInfo toYearInfo(int year, List<PapVersion> versions, List<SocialInsuranceParameters> parameters) {
        YearMonth first = YearMonth.of(year, 1);
        YearMonth last = YearMonth.of(year, 12);
        List<PapVersionInfo> infos = new ArrayList<>();
        int availableMonths = 0;
        for (PapVersion v : versions) {
            if (v.validTo().isBefore(first) || v.validFrom().isAfter(last)) {
                continue;
            }
            YearMonth from = v.validFrom().isBefore(first) ? first : v.validFrom();
            YearMonth to = v.validTo().isAfter(last) ? last : v.validTo();
            infos.add(new PapVersionInfo(v.name(), from.getMonthValue(), to.getMonthValue(), v.available())
                    .source(v.sourceFile() == null ? null : "tax-engine/src/main/pap/" + v.sourceFile()));
            if (v.available()) {
                availableMonths += to.getMonthValue() - from.getMonthValue() + 1;
            }
        }
        YearInfo.StatusEnum status = availableMonths == 12 ? YearInfo.StatusEnum.AVAILABLE
                : availableMonths == 0 ? YearInfo.StatusEnum.UNAVAILABLE : YearInfo.StatusEnum.PARTIAL;
        boolean provisional = false;
        for (SocialInsuranceParameters p : parameters) {
            if (p.validFrom().getYear() <= year && p.validTo().getYear() >= year && p.isProvisional()) {
                provisional = true;
            }
        }
        YearInfo info = new YearInfo(year, status, infos).parametersProvisional(provisional);
        if (status != YearInfo.StatusEnum.AVAILABLE) {
            List<String> missing = new ArrayList<>();
            for (PapVersionInfo i : infos) {
                if (!i.getAvailable()) {
                    missing.add(i.getName() + " (" + i.getValidFromMonth() + "–" + i.getValidToMonth() + ")");
                }
            }
            info.note("Kein Programmablaufplan hinterlegt für: " + String.join(", ", missing)
                    + ". Berechnungen in diesen Monaten liefern PAP_NOT_AVAILABLE.");
        }
        return info;
    }

    /**
     * Rechengrößen eines Monats. {@code basicAllowanceCents} (Grundfreibetrag) bleibt leer: er steckt im PAP und
     * wird über die öffentliche API der tax-engine nicht bereitgestellt (ADR 0003: keine Doppelpflege).
     */
    public YearParameters toYearParameters(int year, int month, SocialInsuranceParameters p) {
        return new YearParameters(year, month)
                .contributionCeilingHealthCareMonthlyCents(p.contributionCeilingHealthCareMonthlyCents())
                .contributionCeilingPensionMonthlyCents(p.contributionCeilingPensionMonthlyCents())
                .contributionCeilingPensionEastMonthlyCents(p.contributionCeilingPensionEastMonthlyCents())
                .healthGeneralRatePercent(NetSalaryMapper.dbl(p.healthGeneralRatePercent()))
                .healthAverageAdditionalRatePercent(NetSalaryMapper.dbl(p.healthAverageAdditionalRatePercent()))
                .careRatePercent(NetSalaryMapper.dbl(p.careRatePercent()))
                .careChildlessSurchargePercent(NetSalaryMapper.dbl(p.careChildlessSurchargePercent()))
                .pensionRatePercent(NetSalaryMapper.dbl(p.pensionRatePercent()))
                .unemploymentRatePercent(NetSalaryMapper.dbl(p.unemploymentRatePercent()))
                .careEmployeeRatePercent(NetSalaryMapper.dbl(p.careEmployeeRatePercent()))
                .careEmployeeRateSaxonyPercent(NetSalaryMapper.dbl(p.careEmployeeRateSaxonyPercent()))
                .careChildDiscountPercent(NetSalaryMapper.dbl(p.careChildDiscountPercent()))
                .transitionFactorF(NetSalaryMapper.dbl(p.transitionFactorF()))
                .minijobLimitMonthlyCents(p.minijobLimitMonthlyCents())
                .transitionZoneUpperLimitMonthlyCents(p.transitionZoneUpperLimitMonthlyCents())
                .maxEmployerSubsidyHealthMonthlyCents(p.maxEmployerSubsidyHealthMonthlyCents())
                .maxEmployerSubsidyCareMonthlyCents(p.maxEmployerSubsidyCareMonthlyCents(false))
                .compulsoryInsuranceLimitYearlyCents(p.compulsoryInsuranceLimitYearlyCents())
                .validFrom(p.validFrom().toString())
                .validTo(p.validTo().toString())
                .provisionalFields(new ArrayList<>(p.provisionalFields()))
                .sources(new ArrayList<>(p.sources()));
    }
}
