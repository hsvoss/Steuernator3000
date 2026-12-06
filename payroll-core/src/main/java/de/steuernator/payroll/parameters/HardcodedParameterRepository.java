package de.steuernator.payroll.parameters;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Hartkodierte Rechengrößen der Sozialversicherung 01/2020–12/2027.
 *
 * <p>Alle Werte exakt aus {@code docs/domain/sozialversicherung-rechengroessen.md} (Stand 04.12.2026),
 * Abschnitte 1–7. Jeder Block trägt seine Quellen (auch über {@link SocialInsuranceParameters#sources()}).
 * Vorläufige Werte 2027 sind über {@code provisional(...)} gekennzeichnet (ADR 0005 Nr. 2).
 *
 * <p>Unveränderlich und threadsicher.
 */
public final class HardcodedParameterRepository implements ParameterRepository {

    /** Erster und letzter Monat, für den Rechengrößen hinterlegt sind. */
    public static final YearMonth FIRST_MONTH = YearMonth.of(2020, 1);
    public static final YearMonth LAST_MONTH = YearMonth.of(2027, 12);

    // Gemeinsame Quellenangaben (Abschnitt 11 des Rechengrößen-Dokuments)
    private static final String SRC_SVRGV = "SV-Rechengrößenverordnung des Jahres (BBG KV/PV, RV/AV, JAEG), "
            + "gesetze-im-internet.de/svbezgrv_<jahr>";
    private static final String SRC_PAP = "Zweitquelle: Konstanten BBGKVPV/BBGRV/KVSATZAG/PVSATZAN der BMF-PAP-XML "
            + "unter tax-engine/src/main/pap";
    private static final String SRC_ZB = "Durchschnittlicher Zusatzbeitragssatz: BMG-Bekanntmachung im BAnz (§ 242a SGB V)";
    private static final String SRC_PV = "§§ 55, 58 SGB XI (Beitragssatz, Kinderlosenzuschlag, Sachsen)";
    private static final String SRC_RV_AV = "§ 158 SGB VI (RV 18,6 %), § 341 SGB III bzw. Beitragssatzverordnung 2019 (AV)";
    private static final String SRC_MINIJOB = "§ 8 SGB IV (Geringfügigkeitsgrenze), § 249b SGB V, § 172 Abs. 3 SGB VI, "
            + "§ 163 Abs. 8 SGB VI, § 40a Abs. 2 EStG";
    private static final String SRC_UEB_A = "§ 20 Abs. 2/2a SGB IV i. d. F. RV-Leistungsverbesserungs- und -Stabilisierungsgesetz, "
            + "§ 2 Abs. 2 BVV i. d. F. ab 01.07.2019; Faktor F: BAnz-Bekanntmachung BMAS";
    private static final String SRC_UEB_B = "§ 20 Abs. 2/2a SGB IV i. d. F. ab 01.10.2022 (BGBl. I 2022 S. 969), "
            + "§ 2 Abs. 2 BVV; Faktor F: BAnz-Bekanntmachung BMAS; lohn-info.de/gleitzone_entwicklung.html";

    private final List<SocialInsuranceParameters> all;

    public HardcodedParameterRepository() {
        this.all = Collections.unmodifiableList(build());
        verify(all);
    }

    @Override
    public SocialInsuranceParameters forMonth(YearMonth month) {
        Objects.requireNonNull(month, "month");
        for (SocialInsuranceParameters p : all) {
            if (p.covers(month)) {
                return p;
            }
        }
        throw new ParametersNotFoundException(month);
    }

    @Override
    public List<SocialInsuranceParameters> all() {
        return all;
    }

    private static List<SocialInsuranceParameters> build() {
        List<SocialInsuranceParameters> list = new ArrayList<>();

        // ---- P2020 (01–12/2020) -------------------------------------------------------------------------
        // Quellen: SVRGV 2020; Ø-ZB 1,1 % (BAnz); PAP 2020: BBGKVPV 56250, KVSATZAG 0,0055, BBGRV 82800/77400;
        // PV 3,05 %, Zuschlag 0,25 %; AV 2,4 % (Beitragssatzverordnung 2019); G 450 €, OG 1.300 €, F 0,7547.
        SocialInsuranceParameters p2020 = base()
                .id("P2020").validFrom("2020-01").validTo("2020-12")
                .healthAverageAdditionalRatePercent("1.1")
                .contributionCeilingHealthCareMonthlyCents(468_750L)       // 56.250 € / 12
                .compulsoryInsuranceLimitYearlyCents(6_255_000L)           // 62.550 €
                .careRatePercent("3.05").careEmployeeRatePercent("1.525").careEmployerRatePercent("1.525")
                .careEmployeeRateSaxonyPercent("2.025").careEmployerRateSaxonyPercent("1.025")
                .careChildlessSurchargePercent("0.25").careChildDiscountPercent(null)
                .unemploymentRatePercent("2.4")
                .contributionCeilingPensionMonthlyCents(690_000L)          // 82.800 € / 12 (West)
                .contributionCeilingPensionEastMonthlyCents(645_000L)      // 77.400 € / 12 (Ost)
                .minijobLimitMonthlyCents(45_000L).transitionZoneUpperLimitMonthlyCents(130_000L)
                .transitionFactorF("0.7547").transitionFormula(TransitionFormula.A)
                .minijobFlatRateHealthPercent("13")
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2020: 1,1 %)", SRC_PV, SRC_RV_AV, SRC_MINIJOB, SRC_UEB_A)
                .build();
        list.add(p2020);

        // ---- P2021 (01–12/2021) -------------------------------------------------------------------------
        // Quellen: SVRGV 2021; Ø-ZB 1,3 %; PAP 2021: BBGKVPV 58050, KVSATZAG 0,0065, BBGRV 85200/80400; F 0,7509.
        SocialInsuranceParameters p2021 = p2020.toBuilder()
                .id("P2021").validFrom("2021-01").validTo("2021-12")
                .healthAverageAdditionalRatePercent("1.3")
                .contributionCeilingHealthCareMonthlyCents(483_750L)       // 58.050 € / 12
                .compulsoryInsuranceLimitYearlyCents(6_435_000L)           // 64.350 €
                .contributionCeilingPensionMonthlyCents(710_000L)          // 85.200 € / 12
                .contributionCeilingPensionEastMonthlyCents(670_000L)      // 80.400 € / 12
                .transitionFactorF("0.7509")
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2021: 1,3 %)", SRC_PV, SRC_RV_AV, SRC_MINIJOB, SRC_UEB_A)
                .build();
        list.add(p2021);

        // ---- P2022a (01–09/2022) ------------------------------------------------------------------------
        // Quellen: SVRGV 2022; Ø-ZB 1,3 %; PAP 2022: BBGKVPV 58050, BBGRV 84600/81000;
        // Kinderlosenzuschlag 0,35 % (GVWG, ab 01.01.2022); Übergangsbereich unverändert (F 0,7509).
        SocialInsuranceParameters p2022a = p2021.toBuilder()
                .id("P2022a").validFrom("2022-01").validTo("2022-09")
                .careChildlessSurchargePercent("0.35")
                .contributionCeilingPensionMonthlyCents(705_000L)          // 84.600 € / 12
                .contributionCeilingPensionEastMonthlyCents(675_000L)      // 81.000 € / 12
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2022: 1,3 %)", SRC_PV + "; Zuschlag 0,35 % ab 2022 (GVWG)",
                        SRC_RV_AV, SRC_MINIJOB, SRC_UEB_A)
                .build();
        list.add(p2022a);

        // ---- P2022b (10–12/2022) ------------------------------------------------------------------------
        // Quellen: Gesetz zur Erhöhung des Schutzes durch den gesetzlichen Mindestlohn (BGBl. I 2022 S. 969):
        // G = 520 € (12,00 € × 130 / 3), OG 1.600 €, neue Formel (Fassung B), F = 0,7009 gesetzlich festgelegt
        // (§ 20 Abs. 2a Satz 3 SGB IV).
        SocialInsuranceParameters p2022b = p2022a.toBuilder()
                .id("P2022b").validFrom("2022-10").validTo("2022-12")
                .minijobLimitMonthlyCents(52_000L).transitionZoneUpperLimitMonthlyCents(160_000L)
                .transitionFactorF("0.7009").transitionFormula(TransitionFormula.B)
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2022: 1,3 %)", SRC_PV, SRC_RV_AV, SRC_MINIJOB, SRC_UEB_B)
                .build();
        list.add(p2022b);

        // ---- P2023a (01–06/2023) ------------------------------------------------------------------------
        // Quellen: SVRGV 2023; Ø-ZB 1,6 %; PAP 2023: BBGKVPV 59850, KVSATZAG 0,008, BBGRV 87600/85200;
        // AV 2,6 % (§ 341 Abs. 2 SGB III); OG 2.000 €; F = 28 / 40,45 = 0,6922.
        SocialInsuranceParameters p2023a = p2022b.toBuilder()
                .id("P2023a").validFrom("2023-01").validTo("2023-06")
                .healthAverageAdditionalRatePercent("1.6")
                .contributionCeilingHealthCareMonthlyCents(498_750L)       // 59.850 € / 12
                .compulsoryInsuranceLimitYearlyCents(6_660_000L)           // 66.600 €
                .unemploymentRatePercent("2.6")
                .contributionCeilingPensionMonthlyCents(730_000L)          // 87.600 € / 12
                .contributionCeilingPensionEastMonthlyCents(710_000L)      // 85.200 € / 12
                .transitionZoneUpperLimitMonthlyCents(200_000L)
                .transitionFactorF("0.6922")
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2023: 1,6 %)", SRC_PV, SRC_RV_AV, SRC_MINIJOB, SRC_UEB_B)
                .build();
        list.add(p2023a);

        // ---- P2023b (07–12/2023) ------------------------------------------------------------------------
        // Quellen: Pflegeunterstützungs- und -entlastungsgesetz PUEG (BGBl. 2023 I Nr. 155): PV 3,4 %,
        // Zuschlag 0,6 %, Abschlag 0,25 % je Kind (2.–5. Kind < 25), Sachsen AN 2,2 % / AG 1,2 %.
        // F bleibt 0,6922 (GSV am 1. Januar maßgeblich).
        SocialInsuranceParameters p2023b = p2023a.toBuilder()
                .id("P2023b").validFrom("2023-07").validTo("2023-12")
                .careRatePercent("3.4").careEmployeeRatePercent("1.7").careEmployerRatePercent("1.7")
                .careEmployeeRateSaxonyPercent("2.2").careEmployerRateSaxonyPercent("1.2")
                .careChildlessSurchargePercent("0.6").careChildDiscountPercent("0.25")
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2023: 1,6 %)", SRC_PV + "; PUEG (BGBl. 2023 I Nr. 155)",
                        SRC_RV_AV, SRC_MINIJOB, SRC_UEB_B)
                .build();
        list.add(p2023b);

        // ---- P2024 (01–12/2024) -------------------------------------------------------------------------
        // Quellen: SVRGV 2024, Bundesregierung „Beitragsbemessungsgrenzen 2024“; Ø-ZB 1,7 % (lohn-info.de);
        // G = 12,41 € × 130 / 3 = 537,77 → 538 €; F = 28 / 40,90 = 0,6846. (Kein PAP 2024 als Zweitquelle.)
        SocialInsuranceParameters p2024 = p2023b.toBuilder()
                .id("P2024").validFrom("2024-01").validTo("2024-12")
                .healthAverageAdditionalRatePercent("1.7")
                .contributionCeilingHealthCareMonthlyCents(517_500L)       // 62.100 € / 12
                .compulsoryInsuranceLimitYearlyCents(6_930_000L)           // 69.300 €
                .contributionCeilingPensionMonthlyCents(755_000L)          // 90.600 € / 12
                .contributionCeilingPensionEastMonthlyCents(745_000L)      // 89.400 € / 12
                .minijobLimitMonthlyCents(53_800L)
                .transitionFactorF("0.6846")
                .clearSources()
                .source(SRC_SVRGV + "; Bundesregierung „Beitragsbemessungsgrenzen 2024“",
                        SRC_ZB + " (2024: 1,7 %; lohn-info.de)", SRC_PV, SRC_RV_AV,
                        SRC_MINIJOB + "; 4. MiLoV (12,41 €)", SRC_UEB_B)
                .build();
        list.add(p2024);

        // ---- P2025 (01–12/2025) -------------------------------------------------------------------------
        // Quellen: SVRGV 2025 (einheitliche RV-BBG, Rentenüberleitungs-Abschlussgesetz); Ø-ZB 2,5 %;
        // PAP 2025: BBGKVPV 66150, KVSATZAG 0,0125, BBGRV 96600, PVSATZAN 0,018/0,023;
        // PV 3,6 %; G = 12,82 € × 130 / 3 = 555,53 → 556 €; F = 28 / 41,90 = 0,6683.
        SocialInsuranceParameters p2025 = p2024.toBuilder()
                .id("P2025").validFrom("2025-01").validTo("2025-12")
                .healthAverageAdditionalRatePercent("2.5")
                .contributionCeilingHealthCareMonthlyCents(551_250L)       // 66.150 € / 12
                .compulsoryInsuranceLimitYearlyCents(7_380_000L)           // 73.800 €
                .careRatePercent("3.6").careEmployeeRatePercent("1.8").careEmployerRatePercent("1.8")
                .careEmployeeRateSaxonyPercent("2.3").careEmployerRateSaxonyPercent("1.3")
                .contributionCeilingPensionMonthlyCents(805_000L)          // 96.600 € / 12 (bundeseinheitlich)
                .contributionCeilingPensionEastMonthlyCents(null)
                .minijobLimitMonthlyCents(55_600L)
                .transitionFactorF("0.6683")
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2025: 2,5 %)", SRC_PV, SRC_RV_AV,
                        SRC_MINIJOB + "; 4. MiLoV (12,82 €)", SRC_UEB_B)
                .build();
        list.add(p2025);

        // ---- P2026 (01–12/2026) -------------------------------------------------------------------------
        // Quellen: SVRGV 2026 (gesetze-im-internet.de/svbezgrv_2026); Ø-ZB 2,9 % (BAnz AT 10.11.2025 B7);
        // PAP 2026: BBGKVPV 69750, BBGRV 101400, AVSATZAN 0,013; G = 13,90 € × 130 / 3 = 602,33 → 603 €;
        // F = 28 / 42,30 = 0,6619 (DRV-Lexikon, DAK).
        SocialInsuranceParameters p2026 = p2025.toBuilder()
                .id("P2026").validFrom("2026-01").validTo("2026-12")
                .healthAverageAdditionalRatePercent("2.9")
                .contributionCeilingHealthCareMonthlyCents(581_250L)       // 69.750 € / 12
                .compulsoryInsuranceLimitYearlyCents(7_740_000L)           // 77.400 €
                .contributionCeilingPensionMonthlyCents(845_000L)          // 101.400 € / 12
                .minijobLimitMonthlyCents(60_300L)
                .transitionFactorF("0.6619")
                .clearSources()
                .source(SRC_SVRGV, SRC_PAP, SRC_ZB + " (2026: 2,9 %; BAnz AT 10.11.2025 B7)", SRC_PV, SRC_RV_AV,
                        SRC_MINIJOB + "; 5. MiLoV (13,90 €)", SRC_UEB_B)
                .build();
        list.add(p2026);

        // ---- P2027 (01–12/2027) -------------------------------------------------------------------------
        // Quellen: SVRGV 2027 (Bundesrat-Zustimmung 20.11.2026, DRV-Meldung 20.11.2026; BBG KV inkl.
        // Sonderanhebung 300 €/Monat nach GKV-Beitragssatzstabilisierungsgesetz); Ø-ZB 2,9 % (BMG 30.10.2026);
        // G = 14,60 € × 130 / 3 = 632,67 → 633 € (5. MiLoV); Minijob-KV-Pauschale 17,5 % (= 14,6 + Ø-ZB,
        // § 249b SGB V n. F.). VORLÄUFIG (⚠️): Kinderlosenzuschlag 0,6 % (PNOG-Entwurf: 0,9 %), RV-Satz 18,6 %
        // (Bekanntmachung ausstehend), F = 32,5 / 42,3 = 0,7683 (BAnz ausstehend), Pauschsteuer 2 %
        // (EStReformG 2027-Entwurf: 5 %).
        SocialInsuranceParameters p2027 = p2026.toBuilder()
                .id("P2027").validFrom("2027-01").validTo("2027-12")
                .healthAverageAdditionalRatePercent("2.9")
                .contributionCeilingHealthCareMonthlyCents(637_500L)       // 76.500 € / 12
                .compulsoryInsuranceLimitYearlyCents(8_415_000L)           // 84.150 €
                .contributionCeilingPensionMonthlyCents(885_000L)          // 106.200 € / 12
                .minijobLimitMonthlyCents(63_300L)
                .transitionFactorF("0.7683")
                .minijobFlatRateHealthPercent("17.5")
                .provisional(SocialInsuranceParameters.CARE_CHILDLESS_SURCHARGE,
                        SocialInsuranceParameters.PENSION_RATE,
                        SocialInsuranceParameters.TRANSITION_FACTOR_F,
                        SocialInsuranceParameters.MINIJOB_FLAT_RATE_TAX)
                .clearSources()
                .source("SV-Rechengrößenverordnung 2027 (Bundesrat-Drs. 576/26, Zustimmung 20.11.2026; DRV-Meldung 20.11.2026)",
                        SRC_ZB + " (2027: 2,9 %; BMG-Pressemitteilung 30.10.2026)",
                        SRC_PV + "; Kinderlosenzuschlag vorläufig 0,6 % (PNOG-Entwurf BT-Drs. 21/8869: 0,9 %)",
                        "RV-Satz vorläufig 18,6 % (Rentenversicherungsbericht 2026)",
                        SRC_MINIJOB + "; 5. MiLoV (14,60 €); KV-Pauschale 17,5 % nach GKV-Beitragssatzstabilisierungsgesetz; "
                                + "Pauschsteuer vorläufig 2 % (EStReformG-2027-Entwurf: 5 %)",
                        SRC_UEB_B + "; F 2027 vorläufig (Zähler 14,6 + 2,9 + 15 = 32,5; GSV 42,3)")
                .build();
        list.add(p2027);

        return list;
    }

    /** Für alle Jahre gleiche Werte (allg. KV-Satz, ermäßigter Satz, RV-Satz, Minijob-Pauschalen). */
    private static SocialInsuranceParameters.Builder base() {
        return SocialInsuranceParameters.builder()
                .healthGeneralRatePercent("14.6")      // § 241 SGB V
                .healthReducedRatePercent("14.0")      // § 243 SGB V
                .pensionRatePercent("18.6")            // § 158 SGB VI
                .minijobFlatRatePensionPercent("15")   // § 172 Abs. 3 SGB VI
                .minijobFlatRateTaxPercent("2")        // § 40a Abs. 2 EStG
                .minijobMinimumPensionBaseCents(17_500L); // § 163 Abs. 8 SGB VI
    }

    /** Prüft Lückenlosigkeit 01/2020–12/2027 und Überschneidungsfreiheit. */
    private static void verify(List<SocialInsuranceParameters> list) {
        YearMonth expected = FIRST_MONTH;
        for (SocialInsuranceParameters p : list) {
            if (!p.validFrom().equals(expected)) {
                throw new IllegalStateException("Lücke oder Überschneidung vor " + p);
            }
            expected = p.validTo().plusMonths(1);
        }
        if (!expected.equals(LAST_MONTH.plusMonths(1))) {
            throw new IllegalStateException("Rechengrößen enden vor " + LAST_MONTH);
        }
    }
}
