package de.steuernator.payroll.tax;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.steuernator.payroll.HealthInsuranceInput;
import de.steuernator.payroll.HealthInsuranceType;
import de.steuernator.payroll.NetSalaryInput;
import de.steuernator.payroll.PayPeriod;
import de.steuernator.payroll.PersonalAttributes;
import de.steuernator.payroll.socialinsurance.SocialInsuranceCalculator;
import de.steuernator.payroll.socialinsurance.SocialInsuranceResult;

/**
 * Belegt die PAP-Eingaben aus der fachlichen Eingabe ({@code docs/domain/pap-eingabeparameter.md}).
 *
 * <p>Es wird immer derselbe vollständige Eingabesatz erzeugt; Eingaben, die eine PAP-Version nicht kennt,
 * haben dann den Wert 0 und werden von {@code LohnsteuerEngine} ignoriert. Alle Eingaben ohne XML-Default
 * (PAP 2020–2025) werden explizit belegt. Jahresabhängige Bedeutungen:
 * <ul>
 *   <li>{@code KRV}: bis 2024 0 = RV West, 1 = RV Ost, 2 = nicht RV-pflichtig; ab 2025 0 = pflichtig, 1 = nicht.</li>
 *   <li>{@code PKV}: bis 2025 0 = GKV, 1 = PKV ohne, 2 = PKV mit AG-Zuschuss; ab 2026 0 = GKV, 1 = PKV.</li>
 *   <li>{@code ALV}, {@code PKPVAGZ}: erst ab 2026 (vorher 0).</li>
 *   <li>{@code PVA}: erst ab 07/2023 (vorher 0).</li>
 * </ul>
 */
public final class PapInputMapper {

    private static final YearMonth CARE_DISCOUNTS_FROM = YearMonth.of(2023, 7);
    private static final int UNIFIED_PENSION_FROM_YEAR = 2025;
    private static final int PKV_BINARY_FROM_YEAR = 2026;
    private static final int ALV_FROM_YEAR = 2026;
    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

    /** In v1 nicht genutzte Eingaben, immer 0 (sonstige Bezüge, Versorgungsbezüge, Hinzurechnung …). */
    private static final List<String> ZERO_BIG_DECIMAL_INPUTS = Collections.unmodifiableList(Arrays.asList(
            "LZZHINZU", "JHINZU", "SONSTB", "STERBE", "SONSTENT", "JRE4", "JRE4ENT", "VMT", "VKAPA", "ENTSCH", "MBV",
            "VBEZ", "VBEZM", "VBEZS", "VBS", "JVBEZ"));
    private static final List<String> ZERO_INT_INPUTS = Collections.unmodifiableList(Arrays.asList("VJAHR", "ZMVB"));

    /**
     * @param in        fachliche Eingabe
     * @param person    aufgelöste persönliche Merkmale
     * @param monthlySi Sozialversicherung des <b>Monats</b> (für {@code PKPVAGZ}, angewandten Zusatzbeitrag)
     * @param re4Cents  steuerpflichtiger Arbeitslohn des Lohnzahlungszeitraums in Cent
     */
    public Map<String, Object> map(NetSalaryInput in, PersonalAttributes person, SocialInsuranceResult monthlySi,
                                   long re4Cents) {
        YearMonth period = in.yearMonth();
        int year = in.year();
        HealthInsuranceInput h = in.healthInsurance();
        boolean privateInsured = h.type() == HealthInsuranceType.PRIVATE;
        Map<String, Object> m = new LinkedHashMap<>();

        // Zeitraum, Lohn, Steuermerkmale
        m.put("LZZ", in.payPeriod() == PayPeriod.YEARLY ? 1 : 2);
        m.put("RE4", BigDecimal.valueOf(re4Cents));
        m.put("STKL", in.taxClass());
        boolean zkfAllowed = in.taxClass() <= 4;
        m.put("ZKF", zkfAllowed ? in.childAllowanceFactor().setScale(1, RoundingMode.UNNECESSARY) : BigDecimal.ZERO);
        boolean factorProcedure = in.taxClass() == 4 && in.factor() != null;
        m.put("af", factorProcedure ? 1 : 0);
        m.put("f", factorProcedure ? in.factor().doubleValue() : 1.0d);
        m.put("R", in.churchMember() ? 1 : 0);
        boolean alter1 = person.reliefAmountForOldAge(year);
        m.put("ALTER1", alter1 ? 1 : 0);
        m.put("AJAHR", alter1 ? person.reliefAmountYear() : 0);
        m.put("LZZFREIB", periodAllowance(in));
        m.put("JFREIB", BigDecimal.valueOf(in.annualTaxAllowanceCents()));

        // Vorsorgepauschale – Sozialversicherungsmerkmale
        if (year < UNIFIED_PENSION_FROM_YEAR) {
            m.put("KRV", !in.pensionInsured() ? 2 : (person.eastLegalArea() ? 1 : 0));
        } else {
            m.put("KRV", in.pensionInsured() ? 0 : 1);
        }
        m.put("ALV", year >= ALV_FROM_YEAR && !in.unemploymentInsured() ? 1 : 0);
        if (year >= PKV_BINARY_FROM_YEAR) {
            m.put("PKV", privateInsured ? 1 : 0);
        } else {
            m.put("PKV", privateInsured ? (h.employerSubsidy() ? 2 : 1) : 0);
        }
        long pkpv = privateInsured && h.privateMonthlyPremiumCents() != null ? h.privateMonthlyPremiumCents() : 0L;
        m.put("PKPV", BigDecimal.valueOf(pkpv));
        long subsidy = 0L;
        if (privateInsured && year >= PKV_BINARY_FROM_YEAR) {
            subsidy = nz(monthlySi.employerSubsidyHealthCents()) + nz(monthlySi.employerSubsidyCareCents());
        }
        m.put("PKPVAGZ", BigDecimal.valueOf(subsidy));
        BigDecimal kvz = BigDecimal.ZERO;
        if (!privateInsured) {
            kvz = monthlySi.additionalContributionRatePercent() != null ? monthlySi.additionalContributionRatePercent()
                    : h.additionalContributionRatePercent();
            if (kvz == null) {
                throw new IllegalStateException("Zusatzbeitragssatz nicht bestimmt");
            }
        }
        m.put("KVZ", kvz);
        m.put("PVS", in.federalState().isSaxony() ? 1 : 0);
        m.put("PVZ", person.childlessSurcharge() ? 1 : 0);
        int pva = !period.isBefore(CARE_DISCOUNTS_FROM) && person.parent()
                ? SocialInsuranceCalculator.childDiscountCount(in.childrenUnder25()) : 0;
        m.put("PVA", BigDecimal.valueOf(pva));

        for (String name : ZERO_BIG_DECIMAL_INPUTS) {
            m.put(name, BigDecimal.ZERO);
        }
        for (String name : ZERO_INT_INPUTS) {
            m.put(name, 0);
        }
        return m;
    }

    /** {@code LZZFREIB}: MONTHLY = Jahresfreibetrag / 12 auf volle Cent aufgerundet; YEARLY = Jahreswert. */
    static BigDecimal periodAllowance(NetSalaryInput in) {
        BigDecimal annual = BigDecimal.valueOf(in.annualTaxAllowanceCents());
        if (in.payPeriod() == PayPeriod.YEARLY) {
            return annual;
        }
        return annual.divide(TWELVE, 0, RoundingMode.CEILING);
    }

    private static long nz(Long v) {
        return v == null ? 0L : v;
    }
}
