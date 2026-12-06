package de.steuernator.api.mapping;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;

import org.junit.jupiter.api.Test;

import de.steuernator.api.generated.model.YearInfo;
import de.steuernator.api.generated.model.YearParameters;
import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.taxengine.LohnsteuerEngine;

class MetadataMapperTest {

    private final MetadataMapper mapper = new MetadataMapper();
    private final LohnsteuerEngine engine = new LohnsteuerEngine();
    private final HardcodedParameterRepository repo = new HardcodedParameterRepository();

    private YearInfo info(int year) {
        return mapper.toYearInfo(year, engine.versions(), repo.all());
    }

    @Test
    void yearStatus() {
        assertThat(info(2026).getStatus()).isEqualTo(YearInfo.StatusEnum.AVAILABLE);
        assertThat(info(2023).getStatus()).isEqualTo(YearInfo.StatusEnum.PARTIAL);
        assertThat(info(2024).getStatus()).isEqualTo(YearInfo.StatusEnum.UNAVAILABLE);
        assertThat(info(2027).getStatus()).isEqualTo(YearInfo.StatusEnum.UNAVAILABLE);
        assertThat(info(2027).getParametersProvisional()).isTrue();
        assertThat(info(2026).getParametersProvisional()).isFalse();
        assertThat(info(2026).getNote()).isNull();
        assertThat(info(2024).getNote()).contains("Lohnsteuer2024Dezember");
    }

    @Test
    void papVersionsWithMonths() {
        YearInfo y2022 = info(2022);
        assertThat(y2022.getPapVersions()).hasSize(2);
        assertThat(y2022.getPapVersions().get(0).getName()).isEqualTo("Lohnsteuer2022BisMai");
        assertThat(y2022.getPapVersions().get(0).getValidFromMonth()).isEqualTo(1);
        assertThat(y2022.getPapVersions().get(0).getValidToMonth()).isEqualTo(5);
        assertThat(y2022.getPapVersions().get(1).getValidFromMonth()).isEqualTo(6);
        assertThat(y2022.getPapVersions().get(1).getAvailable()).isTrue();
        assertThat(y2022.getPapVersions().get(1).getSource()).isEqualTo("tax-engine/src/main/pap/Lohnsteuer2022AbJuni.xml");
    }

    @Test
    void yearParameters() {
        YearParameters p = mapper.toYearParameters(2024, 12, repo.forMonth(YearMonth.of(2024, 12)));
        assertThat(p.getYear()).isEqualTo(2024);
        assertThat(p.getMonth()).isEqualTo(12);
        assertThat(p.getContributionCeilingHealthCareMonthlyCents()).isEqualTo(517_500L);
        assertThat(p.getContributionCeilingPensionMonthlyCents()).isEqualTo(755_000L);
        assertThat(p.getContributionCeilingPensionEastMonthlyCents()).isEqualTo(745_000L);
        assertThat(p.getCareEmployeeRatePercent()).isEqualTo(1.7);
        assertThat(p.getCareEmployeeRateSaxonyPercent()).isEqualTo(2.2);
        assertThat(p.getCareChildDiscountPercent()).isEqualTo(0.25);
        assertThat(p.getTransitionFactorF()).isEqualTo(0.6846);
        assertThat(p.getMinijobLimitMonthlyCents()).isEqualTo(53_800L);
        assertThat(p.getMaxEmployerSubsidyHealthMonthlyCents()).isEqualTo(42_176L);
        assertThat(p.getMaxEmployerSubsidyCareMonthlyCents()).isEqualTo(8_798L);
        assertThat(p.getCompulsoryInsuranceLimitYearlyCents()).isEqualTo(6_930_000L);
        assertThat(p.getValidFrom()).isEqualTo("2024-01");
        assertThat(p.getValidTo()).isEqualTo("2024-12");
        assertThat(p.getBasicAllowanceCents()).isNull();
        assertThat(p.getSources().isEmpty()).isFalse();
        YearParameters p27 = mapper.toYearParameters(2027, 1, repo.forMonth(YearMonth.of(2027, 1)));
        assertThat(p27.getProvisionalFields()).contains("transitionFactorF");
        assertThat(p27.getContributionCeilingPensionEastMonthlyCents()).isNull();
    }
}
