package de.steuernator.payroll.parameters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Vollständigkeit und Werte der Rechengrößen ({@code docs/domain/sozialversicherung-rechengroessen.md}). */
class HardcodedParameterRepositoryTest {

    private final HardcodedParameterRepository repo = new HardcodedParameterRepository();

    @Test
    void everyMonthFrom2020To2027HasExactlyOneParameterSet() {
        int months = 0;
        for (YearMonth ym = YearMonth.of(2020, 1); !ym.isAfter(YearMonth.of(2027, 12)); ym = ym.plusMonths(1)) {
            SocialInsuranceParameters p = repo.forMonth(ym);
            assertThat(p.covers(ym)).as(ym.toString()).isTrue();
            int matches = 0;
            for (SocialInsuranceParameters q : repo.all()) {
                if (q.covers(ym)) {
                    matches++;
                }
            }
            assertThat(matches).as(ym + " Anzahl Sätze").isEqualTo(1);
            assertThat(p.sources().isEmpty()).as(ym + " Quellen").isFalse();
            months++;
        }
        assertThat(months).isEqualTo(96);
        assertThat(repo.all()).hasSize(10);
    }

    @Test
    void monthsOutsideTheRangeAreNotFound() {
        assertThatThrownBy(() -> repo.forMonth(YearMonth.of(2019, 12))).isInstanceOf(ParametersNotFoundException.class);
        assertThatThrownBy(() -> repo.forMonth(YearMonth.of(2028, 1))).isInstanceOf(ParametersNotFoundException.class);
    }

    @Test
    void midyearChangesAreResolvedByMonth() {
        assertThat(repo.forMonth(YearMonth.of(2022, 9)).id()).isEqualTo("P2022a");
        assertThat(repo.forMonth(YearMonth.of(2022, 10)).id()).isEqualTo("P2022b");
        assertThat(repo.forMonth(YearMonth.of(2022, 9)).minijobLimitMonthlyCents()).isEqualTo(45_000L);
        assertThat(repo.forMonth(YearMonth.of(2022, 10)).minijobLimitMonthlyCents()).isEqualTo(52_000L);
        assertThat(repo.forMonth(YearMonth.of(2022, 10)).transitionFormula()).isEqualTo(TransitionFormula.B);
        assertThat(repo.forMonth(YearMonth.of(2023, 6)).careRatePercent()).isEqualByComparingTo("3.05");
        assertThat(repo.forMonth(YearMonth.of(2023, 7)).careRatePercent()).isEqualByComparingTo("3.4");
        assertThat(repo.forMonth(YearMonth.of(2023, 6)).careChildDiscountPercent()).isNull();
        assertThat(repo.forMonth(YearMonth.of(2023, 7)).careChildDiscountPercent()).isEqualByComparingTo("0.25");
        assertThat(repo.forMonth(YearMonth.of(2023, 7)).transitionFactorF()).isEqualByComparingTo("0.6922");
    }

    @Test
    void keyValuesPerYear() {
        // id, BBG KV, BBG RV West, BBG RV Ost, Ø-ZB, PV gesamt, Zuschlag, AV, G, OG, F, JAEG
        Object[][] rows = {
            {"2020-06", 468_750L, 690_000L, 645_000L, "1.1", "3.05", "0.25", "2.4", 45_000L, 130_000L, "0.7547", 6_255_000L},
            {"2021-06", 483_750L, 710_000L, 670_000L, "1.3", "3.05", "0.25", "2.4", 45_000L, 130_000L, "0.7509", 6_435_000L},
            {"2022-06", 483_750L, 705_000L, 675_000L, "1.3", "3.05", "0.35", "2.4", 45_000L, 130_000L, "0.7509", 6_435_000L},
            {"2022-11", 483_750L, 705_000L, 675_000L, "1.3", "3.05", "0.35", "2.4", 52_000L, 160_000L, "0.7009", 6_435_000L},
            {"2023-03", 498_750L, 730_000L, 710_000L, "1.6", "3.05", "0.35", "2.6", 52_000L, 200_000L, "0.6922", 6_660_000L},
            {"2023-09", 498_750L, 730_000L, 710_000L, "1.6", "3.4", "0.6", "2.6", 52_000L, 200_000L, "0.6922", 6_660_000L},
            {"2024-06", 517_500L, 755_000L, 745_000L, "1.7", "3.4", "0.6", "2.6", 53_800L, 200_000L, "0.6846", 6_930_000L},
            {"2025-06", 551_250L, 805_000L, null, "2.5", "3.6", "0.6", "2.6", 55_600L, 200_000L, "0.6683", 7_380_000L},
            {"2026-06", 581_250L, 845_000L, null, "2.9", "3.6", "0.6", "2.6", 60_300L, 200_000L, "0.6619", 7_740_000L},
            {"2027-06", 637_500L, 885_000L, null, "2.9", "3.6", "0.6", "2.6", 63_300L, 200_000L, "0.7683", 8_415_000L},
        };
        for (Object[] r : rows) {
            SocialInsuranceParameters p = repo.forMonth(YearMonth.parse((String) r[0]));
            String l = (String) r[0];
            assertThat(p.contributionCeilingHealthCareMonthlyCents()).as(l + " BBG KV").isEqualTo(r[1]);
            assertThat(p.contributionCeilingPensionMonthlyCents()).as(l + " BBG RV").isEqualTo(r[2]);
            assertThat(p.contributionCeilingPensionEastMonthlyCents()).as(l + " BBG RV Ost").isEqualTo(r[3]);
            assertThat(p.healthAverageAdditionalRatePercent()).as(l + " ZB").isEqualByComparingTo((String) r[4]);
            assertThat(p.careRatePercent()).as(l + " PV").isEqualByComparingTo((String) r[5]);
            assertThat(p.careChildlessSurchargePercent()).as(l + " Zuschlag").isEqualByComparingTo((String) r[6]);
            assertThat(p.unemploymentRatePercent()).as(l + " AV").isEqualByComparingTo((String) r[7]);
            assertThat(p.minijobLimitMonthlyCents()).as(l + " G").isEqualTo(r[8]);
            assertThat(p.transitionZoneUpperLimitMonthlyCents()).as(l + " OG").isEqualTo(r[9]);
            assertThat(p.transitionFactorF()).as(l + " F").isEqualByComparingTo((String) r[10]);
            assertThat(p.compulsoryInsuranceLimitYearlyCents()).as(l + " JAEG").isEqualTo(r[11]);
            assertThat(p.healthGeneralRatePercent()).as(l + " KV").isEqualByComparingTo("14.6");
            assertThat(p.pensionRatePercent()).as(l + " RV").isEqualByComparingTo("18.6");
        }
    }

    @Test
    void factorFMatchesNumeratorDividedByTotalRateOnFirstOfJanuary() {
        for (SocialInsuranceParameters p : repo.all()) {
            if (p.id().equals("P2022b")) {
                // gesetzlich festgelegt (§ 20 Abs. 2a Satz 3 SGB IV); 28 / 39,95 ergibt ebenfalls 0,7009
                assertThat(p.transitionFactorF()).isEqualByComparingTo("0.7009");
            }
            SocialInsuranceParameters jan = repo.forMonth(YearMonth.of(p.validFrom().getYear(), 1));
            BigDecimal gsv = jan.pensionRatePercent().add(jan.careRatePercent()).add(jan.unemploymentRatePercent())
                    .add(jan.healthGeneralRatePercent()).add(jan.healthAverageAdditionalRatePercent());
            BigDecimal numerator = p.minijobFlatRateHealthPercent().add(p.minijobFlatRatePensionPercent());
            if (p.transitionFormula() == TransitionFormula.A) {
                numerator = numerator.add(p.minijobFlatRateTaxPercent());   // 13 + 15 + 2 = 30
            }
            BigDecimal f = numerator.divide(gsv, 4, RoundingMode.HALF_UP);
            assertThat(p.transitionFactorF()).as(p.id() + " F").isEqualByComparingTo(f);
        }
    }

    @Test
    void maximumEmployerSubsidiesMatchControlTable() {
        // Abschnitt 7: KV-, PV-, PV-Sachsen-Höchstzuschuss
        Object[][] rows = {
            {"2020-01", 36_797L, 7_148L, 4_805L}, {"2021-01", 38_458L, 7_377L, 4_958L},
            {"2022-01", 38_458L, 7_377L, 4_958L}, {"2022-12", 38_458L, 7_377L, 4_958L},
            {"2023-01", 40_399L, 7_606L, 5_112L}, {"2023-07", 40_399L, 8_479L, 5_985L},
            {"2024-01", 42_176L, 8_798L, 6_210L}, {"2025-01", 47_132L, 9_923L, 7_166L},
            {"2026-01", 50_859L, 10_463L, 7_556L}, {"2027-01", 55_781L, 11_475L, 8_288L},
        };
        for (Object[] r : rows) {
            SocialInsuranceParameters p = repo.forMonth(YearMonth.parse((String) r[0]));
            assertThat(p.maxEmployerSubsidyHealthMonthlyCents()).as(r[0] + " KV").isEqualTo(r[1]);
            assertThat(p.maxEmployerSubsidyCareMonthlyCents(false)).as(r[0] + " PV").isEqualTo(r[2]);
            assertThat(p.maxEmployerSubsidyCareMonthlyCents(true)).as(r[0] + " PV SN").isEqualTo(r[3]);
        }
    }

    @Test
    void eastWestCeilingUntil2024AndUnifiedFrom2025() {
        SocialInsuranceParameters p2024 = repo.forMonth(YearMonth.of(2024, 12));
        SocialInsuranceParameters p2025 = repo.forMonth(YearMonth.of(2025, 1));
        assertThat(p2024.contributionCeilingPensionMonthlyCents(true)).isEqualTo(745_000L);
        assertThat(p2024.contributionCeilingPensionMonthlyCents(false)).isEqualTo(755_000L);
        assertThat(p2025.contributionCeilingPensionMonthlyCents(true)).isEqualTo(805_000L);
        assertThat(p2025.contributionCeilingPensionMonthlyCents(false)).isEqualTo(805_000L);
    }

    @Test
    void only2027IsProvisional() {
        List<SocialInsuranceParameters> all = repo.all();
        for (SocialInsuranceParameters p : all) {
            assertThat(p.isProvisional()).as(p.id()).isEqualTo(p.id().equals("P2027"));
        }
        SocialInsuranceParameters p2027 = repo.forMonth(YearMonth.of(2027, 1));
        assertThat(p2027.provisionalFields()).contains("careChildlessSurchargePercent", "pensionRatePercent",
                "transitionFactorF", "minijobFlatRateTaxPercent");
        assertThat(p2027.minijobFlatRateHealthPercent()).isEqualByComparingTo("17.5");
        assertThat(p2027.minijobPensionEmployeeRatePercent()).isEqualByComparingTo("3.6");
    }
}
