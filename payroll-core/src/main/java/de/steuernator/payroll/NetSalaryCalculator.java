package de.steuernator.payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import de.steuernator.payroll.InvalidInputException.FieldError;
import de.steuernator.payroll.parameters.ParameterRepository;
import de.steuernator.payroll.parameters.SocialInsuranceParameters;
import de.steuernator.payroll.socialinsurance.SocialInsuranceCalculator;
import de.steuernator.payroll.socialinsurance.SocialInsuranceInput;
import de.steuernator.payroll.socialinsurance.SocialInsuranceResult;
import de.steuernator.payroll.tax.ChurchTaxCalculator;
import de.steuernator.payroll.tax.PapInputMapper;
import de.steuernator.taxengine.LohnsteuerEngine;
import de.steuernator.taxengine.LohnsteuerResult;
import de.steuernator.taxengine.PapNotAvailableException;
import de.steuernator.taxengine.PapVersion;

/**
 * Brutto-Netto-Orchestrierung (Ablauf {@code docs/architecture/overview.md}, Festlegungen ADR 0005).
 *
 * <ol>
 *   <li>Eingabe validieren und normalisieren (Monat/Jahr, geldwerter Vorteil).</li>
 *   <li>Für den Abrechnungsmonat muss ein PAP vorliegen, sonst {@link PapNotAvailableException} (auch bei
 *       Minijob – keine Teilergebnisse, ADR 0005 Nr. 1).</li>
 *   <li>Sozialversicherung des Monats (YEARLY: AE = round(Jahresbrutto / 12), Ergebnis × 12).</li>
 *   <li>Lohnsteuer über den PAP ({@code LZZ} 2 bzw. 1); Minijob: keine Lohnsteuer (Pauschsteuer AG).</li>
 *   <li>Kirchensteuer aus {@code BK}.</li>
 *   <li>Netto und Auszahlung, Hinweise.</li>
 * </ol>
 *
 * <p>Threadsicher, sofern Repository und Engine es sind (beide Standardimplementierungen sind es).
 */
public final class NetSalaryCalculator {

    /** Höchstzahl Kurvenpunkte (Spec: {@code (to − from) / step + 1 ≤ 1000}). */
    public static final int MAX_CURVE_POINTS = 1000;

    private static final int MIN_YEAR = 2020;
    private static final int MAX_YEAR = 2027;
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal MAX_ZKF = BigDecimal.valueOf(20);
    private static final BigDecimal MIN_FACTOR = new BigDecimal("0.001");
    private static final BigDecimal MAX_FACTOR = new BigDecimal("0.999");
    private static final BigDecimal MAX_ADDITIONAL_RATE = BigDecimal.TEN;

    private final LohnsteuerEngine engine;
    private final ParameterRepository repository;
    private final SocialInsuranceCalculator socialInsurance;
    private final PapInputMapper papInputMapper = new PapInputMapper();
    private final ChurchTaxCalculator churchTax = new ChurchTaxCalculator();

    public NetSalaryCalculator(LohnsteuerEngine engine, ParameterRepository repository) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.socialInsurance = new SocialInsuranceCalculator(repository);
    }

    /**
     * Berechnet Netto und Auszahlung.
     *
     * @throws InvalidInputException    bei fachlich ungültiger Eingabe
     * @throws PapNotAvailableException wenn für den Abrechnungsmonat kein PAP vorliegt
     */
    public NetSalaryOutput calculate(NetSalaryInput in) {
        Objects.requireNonNull(in, "in");
        List<FieldError> errors = validate(in);
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        PapVersion pap = requirePap(in.yearMonth());
        return calculateValidated(in, pap, true);
    }

    /**
     * Kurve über Jahresbruttogehälter {@code from, from + step, …, ≤ to}; je Punkt Monatsbeträge
     * (Monatsbrutto = Jahresbrutto / 12, kaufmännisch auf Cent gerundet; LZZ = Monat).
     *
     * @throws InvalidInputException    bei ungültiger Basis-Eingabe ({@code baseRequest.*}) oder Bereich
     * @throws PapNotAvailableException wenn für den Monat der Basis-Eingabe kein PAP vorliegt
     */
    public NetSalaryCurve curve(NetSalaryInput base, long fromYearlyGrossCents, long toYearlyGrossCents,
                                long stepYearlyGrossCents) {
        Objects.requireNonNull(base, "base");
        List<FieldError> errors = new ArrayList<>();
        for (FieldError e : validate(base)) {
            errors.add(e.withPrefix("baseRequest."));
        }
        if (fromYearlyGrossCents < 0) {
            errors.add(new FieldError("fromYearlyGrossCents", "darf nicht negativ sein"));
        }
        if (stepYearlyGrossCents <= 0) {
            errors.add(new FieldError("stepYearlyGrossCents", "muss größer als 0 sein"));
        }
        if (toYearlyGrossCents < fromYearlyGrossCents) {
            errors.add(new FieldError("toYearlyGrossCents", "muss größer oder gleich fromYearlyGrossCents sein"));
        } else if (stepYearlyGrossCents > 0
                && (toYearlyGrossCents - fromYearlyGrossCents) / stepYearlyGrossCents + 1 > MAX_CURVE_POINTS) {
            errors.add(new FieldError("stepYearlyGrossCents",
                    "(to − from) / step + 1 darf " + MAX_CURVE_POINTS + " nicht überschreiten"));
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        PapVersion pap = requirePap(base.yearMonth());
        List<NetSalaryCurve.Point> points = new ArrayList<>();
        for (long yearly = fromYearlyGrossCents; yearly <= toYearlyGrossCents; yearly += stepYearlyGrossCents) {
            NetSalaryInput point = base.toBuilder().payPeriod(PayPeriod.MONTHLY)
                    .grossCents(divideRounded(yearly, 12)).build();
            points.add(new NetSalaryCurve.Point(yearly, calculateValidated(point, pap, false)));
        }
        return new NetSalaryCurve(pap.name(), points);
    }

    // ---- Kern ---------------------------------------------------------------------------------------

    private NetSalaryOutput calculateValidated(NetSalaryInput in, PapVersion pap, boolean withNotices) {
        YearMonth period = in.yearMonth();
        SocialInsuranceParameters params = repository.forMonth(period);
        PersonalAttributes person = PersonalAttributes.resolve(in);
        boolean yearly = in.payPeriod() == PayPeriod.YEARLY;
        int periods = yearly ? 12 : 1;

        long benefitPeriod = in.companyCarBenefitMonthlyCents() * periods;
        long taxableGross = in.grossCents() + benefitPeriod;
        long monthlyEarnings = yearly ? divideRounded(taxableGross, 12) : taxableGross;

        SocialInsuranceInput siIn = SocialInsuranceInput.builder()
                .month(period)
                .earningsCents(monthlyEarnings)
                .healthInsurance(in.healthInsurance())
                .saxony(in.federalState().isSaxony())
                .childlessSurcharge(person.childlessSurcharge())
                .parent(person.parent())
                .childrenUnder25(in.childrenUnder25())
                .eastLegalArea(person.eastLegalArea())
                .pensionInsured(in.pensionInsured())
                .unemploymentInsured(in.unemploymentInsured())
                .build();
        SocialInsuranceResult monthlySi = socialInsurance.calculate(siIn, params);

        TaxBreakdown taxes;
        if (monthlySi.employmentType() == EmploymentType.MINIJOB) {
            taxes = TaxBreakdown.none();
        } else {
            Map<String, Object> papInputs = papInputMapper.map(in, person, monthlySi, taxableGross);
            LohnsteuerResult r = engine.calculate(period, papInputs);
            long church = churchTax.churchTaxCents(r.churchTaxBaseCents(), in.federalState(), in.churchMember());
            taxes = new TaxBreakdown(r.incomeTaxCents(), r.solidaritySurchargeCents(), church,
                    in.churchMember() ? churchTax.rate(in.federalState()) : null, r.churchTaxBaseCents());
        }

        NetSalaryOutput.Builder out = NetSalaryOutput.builder()
                .year(in.year()).month(in.month()).payPeriod(in.payPeriod())
                .grossCents(in.grossCents()).taxableGrossCents(taxableGross).companyCarBenefitCents(benefitPeriod)
                .taxes(taxes).socialInsurance(monthlySi.scaled(periods)).papVersion(pap.name());
        if (withNotices) {
            out.notices(notices(in, params, person, monthlySi));
        }
        return out.build();
    }

    private List<Notice> notices(NetSalaryInput in, SocialInsuranceParameters params, PersonalAttributes person,
                                 SocialInsuranceResult monthlySi) {
        List<Notice> n = new ArrayList<>();
        if (params.isProvisional()) {
            n.add(new Notice(Notice.PROVISIONAL_PARAMETERS, "Vorläufige Rechengrößen für " + in.yearMonth()
                    + " (noch nicht amtlich verkündet): " + String.join(", ", params.provisionalFields())));
        }
        if (person.parentImplied()) {
            n.add(new Notice(Notice.PARENT_IMPLIED, "Elterneigenschaft wurde aus Kinderzahl bzw. Kinderfreibeträgen "
                    + "abgeleitet: kein Kinderlosenzuschlag zur Pflegeversicherung."));
        }
        if (person.legalAreaAssumed()) {
            n.add(new Notice(Notice.LEGAL_AREA_ASSUMED, "Berlin: Rechtskreis West für die Beitragsbemessungsgrenze "
                    + "der Renten-/Arbeitslosenversicherung angenommen (übersteuerbar mit pensionLegalArea)."));
        }
        switch (monthlySi.employmentType()) {
            case MINIJOB:
                n.add(new Notice(Notice.MINIJOB, "Geringfügige Beschäftigung: keine Lohnsteuer für den Arbeitnehmer; "
                        + "angenommen wird die Pauschsteuer des Arbeitgebers nach § 40a Abs. 2 EStG."));
                break;
            case TRANSITION_ZONE:
                n.add(new Notice(Notice.TRANSITION_ZONE, "Übergangsbereich (§ 20 Abs. 2 SGB IV): reduzierte "
                        + "Arbeitnehmerbeiträge zur Sozialversicherung."));
                break;
            default:
                break;
        }
        if (in.healthInsurance().type() == HealthInsuranceType.PRIVATE) {
            n.add(new Notice(Notice.PKV_SELF_PAYER, "Annahme: Der Arbeitgeber führt die PKV-Prämie ab. Zahlt der "
                    + "Arbeitnehmer die Prämie selbst, erhöht sich die Überweisung des Arbeitgebers um die volle Prämie "
                    + "(Eigenanteil plus Zuschuss)."));
            if (monthlySi.employmentType() == EmploymentType.MINIJOB) {
                n.add(new Notice(Notice.PKV_NO_SUBSIDY_MINIJOB, "Bei geringfügiger Beschäftigung besteht kein "
                        + "Anspruch auf einen Arbeitgeberzuschuss zur PKV."));
            }
            if (monthlySi.earningsCents() * 12 < params.compulsoryInsuranceLimitYearlyCents()) {
                n.add(new Notice(Notice.PKV_BELOW_JAEG, "Das Arbeitsentgelt liegt unter der Jahresarbeitsentgeltgrenze ("
                        + euros(params.compulsoryInsuranceLimitYearlyCents()) + " €); private Krankenversicherung ist "
                        + "dann nur in Ausnahmefällen möglich."));
            }
        }
        if (in.payPeriod() == PayPeriod.YEARLY && hasMidyearChange(in.year())) {
            n.add(new Notice(Notice.YEARLY_WITH_MIDYEAR_CHANGE, "Im Jahr " + in.year() + " ändert sich der "
                    + "Rechtsstand unterjährig; die Jahresberechnung verwendet den Rechtsstand von " + in.yearMonth()
                    + " für das ganze Jahr."));
        }
        return n;
    }

    /** Unterjähriger Wechsel von Rechengrößen oder PAP-Version im Kalenderjahr. */
    boolean hasMidyearChange(int year) {
        Set<String> paramIds = new LinkedHashSet<>();
        Set<String> paps = new LinkedHashSet<>();
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(year, m);
            paramIds.add(repository.forMonth(ym).id());
            for (PapVersion v : engine.versions()) {
                if (v.covers(ym)) {
                    paps.add(v.name());
                }
            }
        }
        return paramIds.size() > 1 || paps.size() > 1;
    }

    private PapVersion requirePap(YearMonth period) {
        for (PapVersion v : engine.versions()) {
            if (v.covers(period)) {
                if (!v.available()) {
                    throw new PapNotAvailableException(period, v.name());
                }
                return v;
            }
        }
        throw new PapNotAvailableException(period);
    }

    // ---- Validierung --------------------------------------------------------------------------------

    /** Fachliche Validierung; Feldpfade wie in der API. Leere Liste = gültig. */
    public static List<FieldError> validate(NetSalaryInput in) {
        List<FieldError> e = new ArrayList<>();
        if (in.year() < MIN_YEAR || in.year() > MAX_YEAR) {
            e.add(new FieldError("year", "muss zwischen " + MIN_YEAR + " und " + MAX_YEAR + " liegen"));
        }
        if (in.month() < 1 || in.month() > 12) {
            e.add(new FieldError("month", "muss zwischen 1 und 12 liegen"));
        }
        if (in.grossCents() < 0) {
            e.add(new FieldError("grossCents", "darf nicht negativ sein"));
        }
        if (in.companyCarBenefitMonthlyCents() < 0) {
            e.add(new FieldError("companyCarBenefitMonthlyCents", "darf nicht negativ sein"));
        }
        if (in.annualTaxAllowanceCents() < 0) {
            e.add(new FieldError("annualTaxAllowanceCents", "darf nicht negativ sein"));
        }
        if (in.taxClass() < 1 || in.taxClass() > 6) {
            e.add(new FieldError("taxClass", "muss zwischen 1 und 6 liegen"));
        }
        if (in.factor() != null) {
            if (in.taxClass() != 4) {
                e.add(new FieldError("factor", "ist nur bei Steuerklasse IV zulässig"));
            } else if (in.factor().compareTo(MIN_FACTOR) < 0 || in.factor().compareTo(MAX_FACTOR) > 0
                    || in.factor().stripTrailingZeros().scale() > 3) {
                e.add(new FieldError("factor", "muss zwischen 0,001 und 0,999 liegen (höchstens drei Nachkommastellen)"));
            }
        }
        BigDecimal zkf = in.childAllowanceFactor();
        if (zkf.signum() < 0 || zkf.compareTo(MAX_ZKF) > 0
                || zkf.remainder(HALF).signum() != 0) {
            e.add(new FieldError("childAllowanceFactor", "muss ein Vielfaches von 0,5 zwischen 0 und 20 sein"));
        }
        if (in.childrenUnder25() < 0 || in.childrenUnder25() > 20) {
            e.add(new FieldError("childrenUnder25", "muss zwischen 0 und 20 liegen"));
        }
        if (in.birthYear() != null && (in.birthYear() < 1900 || in.birthYear() > in.year())) {
            e.add(new FieldError("birthYear", "muss zwischen 1900 und dem Abrechnungsjahr liegen"));
        }
        if (in.birthMonth() != null && (in.birthMonth() < 1 || in.birthMonth() > 12)) {
            e.add(new FieldError("birthMonth", "muss zwischen 1 und 12 liegen"));
        }
        if (in.age() != null && (in.age() < 14 || in.age() > 120)) {
            e.add(new FieldError("age", "muss zwischen 14 und 120 liegen"));
        }
        HealthInsuranceInput h = in.healthInsurance();
        BigDecimal zb = h.additionalContributionRatePercent();
        if (zb != null && h.type().isStatutory() && (zb.signum() < 0 || zb.compareTo(MAX_ADDITIONAL_RATE) > 0)) {
            e.add(new FieldError("healthInsurance.additionalContributionRatePercent", "muss zwischen 0 und 10 liegen"));
        }
        if (h.type() == HealthInsuranceType.PRIVATE) {
            Long premium = h.privateMonthlyPremiumCents();
            Long care = h.privateMonthlyCarePremiumCents();
            if (premium == null) {
                e.add(new FieldError("healthInsurance.privateMonthlyPremiumCents", "ist bei PRIVATE erforderlich"));
            } else if (premium < 0) {
                e.add(new FieldError("healthInsurance.privateMonthlyPremiumCents", "darf nicht negativ sein"));
            }
            if (care == null && h.employerSubsidy()) {
                e.add(new FieldError("healthInsurance.privateMonthlyCarePremiumCents", "ist bei Arbeitgeberzuschuss "
                        + "erforderlich, weil die Höchstzuschüsse für KV und PV getrennt gelten"));
            } else if (care != null && (care < 0 || (premium != null && care > premium))) {
                e.add(new FieldError("healthInsurance.privateMonthlyCarePremiumCents",
                        "muss zwischen 0 und privateMonthlyPremiumCents liegen"));
            }
        }
        return e;
    }

    // ---- Hilfen ---------------------------------------------------------------------------------------

    /** {@code value / divisor}, kaufmännisch auf ganze Cent gerundet. */
    static long divideRounded(long value, int divisor) {
        return BigDecimal.valueOf(value).divide(BigDecimal.valueOf(divisor), 0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String euros(long cents) {
        return BigDecimal.valueOf(cents).movePointLeft(2).setScale(0, RoundingMode.DOWN).toPlainString();
    }
}
