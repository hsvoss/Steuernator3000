import type {
  CurvePoint,
  NetSalaryCurve,
  NetSalaryRequest,
  NetSalaryResult,
  Problem,
  YearInfo,
  YearParameters,
} from '../../src/api/types';

/**
 * Fixture-Antworten im Format von `api/openapi.yaml`.
 * Werte orientieren sich an 2026 (4.500 € / Monat, Steuerklasse I, NRW, GKV 2,9 %, kinderlos, 30 Jahre),
 * sind aber Testdaten – keine Referenzwerte für die Fachlogik.
 */

export const yearsFixture: YearInfo[] = [2020, 2021, 2022, 2023, 2024, 2025, 2026, 2027].map((year) => ({
  year,
  status: year === 2027 ? 'UNAVAILABLE' : 'AVAILABLE',
  papVersions:
    year === 2022
      ? [
          { name: 'Lohnsteuer2022', validFromMonth: 1, validToMonth: 5, available: true },
          { name: 'Lohnsteuer2022Juni', validFromMonth: 6, validToMonth: 12, available: true },
        ]
      : [{ name: `Lohnsteuer${year}`, validFromMonth: 1, validToMonth: 12, available: year !== 2027 }],
  ...(year === 2027 && { note: 'Der PAP 2027 ist noch nicht veröffentlicht.', parametersProvisional: true }),
}));

export const parameters2026Fixture: YearParameters = {
  year: 2026,
  month: 12,
  basicAllowanceCents: 1_234_800,
  contributionCeilingHealthCareMonthlyCents: 581_250,
  contributionCeilingPensionMonthlyCents: 845_000,
  healthGeneralRatePercent: 14.6,
  healthAverageAdditionalRatePercent: 2.9,
  careRatePercent: 3.6,
  careChildlessSurchargePercent: 0.6,
  pensionRatePercent: 18.6,
  unemploymentRatePercent: 2.6,
  minijobLimitMonthlyCents: 60_300,
  transitionZoneUpperLimitMonthlyCents: 200_000,
  maxEmployerSubsidyHealthMonthlyCents: 54_053,
  maxEmployerSubsidyCareMonthlyCents: 10_463,
  validFrom: '2026-01',
  validTo: '2026-12',
  provisionalFields: [],
  sources: ['SV-Rechengrößenverordnung 2026'],
};

export const netSalary2026Fixture: NetSalaryResult = {
  year: 2026,
  month: 12,
  payPeriod: 'MONTHLY',
  grossCents: 450_000,
  taxableGrossCents: 450_000,
  taxes: {
    incomeTaxCents: 56_350,
    solidaritySurchargeCents: 0,
    churchTaxCents: 0,
    churchTaxRatePercent: 9,
    churchTaxBaseCents: 56_350,
    totalCents: 56_350,
  },
  socialInsurance: {
    healthCents: 39_375,
    careCents: 10_800,
    pensionCents: 41_850,
    unemploymentCents: 5_850,
    totalCents: 97_875,
  },
  netCents: 295_775,
  payoutCents: 295_775,
  employer: {
    healthCents: 39_375,
    careCents: 8_100,
    pensionCents: 41_850,
    unemploymentCents: 5_850,
    socialInsuranceCents: 95_175,
    totalCostCents: 545_175,
  },
  appliedRates: {
    healthEmployeeRatePercent: 8.75,
    careEmployeeRatePercent: 2.4,
    pensionEmployeeRatePercent: 9.3,
    unemploymentEmployeeRatePercent: 1.3,
    healthCareAssessmentBaseCents: 450_000,
    pensionUnemploymentAssessmentBaseCents: 450_000,
    employmentType: 'REGULAR',
  },
  papVersion: 'Lohnsteuer2026',
  notices: [],
};

/**
 * Kurve 0–130.000 € in 1.000-€-Schritten. Die Beträge sind grobe, deterministische Testwerte
 * (keine Steuerlogik): SV-Anteile bis zur BBG, Steuer als glatte Funktion.
 */
export function curveFixture(): NetSalaryCurve {
  const points: CurvePoint[] = [];
  for (let yearly = 0; yearly <= 13_000_000; yearly += 100_000) {
    const gross = Math.round(yearly / 12);
    const kvBase = Math.min(gross, 581_250);
    const rvBase = Math.min(gross, 845_000);
    const healthCents = Math.round(kvBase * 0.0875);
    const careCents = Math.round(kvBase * 0.024);
    const pensionCents = Math.round(rvBase * 0.093);
    const unemploymentCents = Math.round(rvBase * 0.013);
    const incomeTaxCents = Math.max(0, Math.round((gross - 110_000) * 0.22));
    const solidaritySurchargeCents = gross > 900_000 ? Math.round(incomeTaxCents * 0.03) : 0;
    const netCents =
      gross -
      healthCents -
      careCents -
      pensionCents -
      unemploymentCents -
      incomeTaxCents -
      solidaritySurchargeCents;
    points.push({
      yearlyGrossCents: yearly,
      monthly: {
        grossCents: gross,
        netCents,
        payoutCents: netCents,
        employmentType: gross <= 60_300 ? 'MINIJOB' : gross <= 200_000 ? 'TRANSITION_ZONE' : 'REGULAR',
        incomeTaxCents,
        solidaritySurchargeCents,
        churchTaxCents: 0,
        healthCents,
        careCents,
        pensionCents,
        unemploymentCents,
      },
    });
  }
  return { papVersion: 'Lohnsteuer2026', points };
}

export function papNotAvailableProblem(year: number): Problem {
  return {
    type: 'https://steuernator3000.de/problems/pap-not-available',
    title: 'Programmablaufplan nicht verfügbar',
    status: 422,
    detail: `Für den Zeitraum 12/${year} ist kein Programmablaufplan hinterlegt.`,
    code: 'PAP_NOT_AVAILABLE',
  };
}

/**
 * Leitet aus dem Basis-Ergebnis eine Antwort passend zur Anfrage ab (nur Testlogik, keine Fachlogik):
 * geldwerter Vorteil → Auszahlung = Netto − Vorteil; PKV → Eigenanteil statt KV/PV, AG-Zuschüsse, Hinweis.
 */
export function netSalaryFor(body: NetSalaryRequest): NetSalaryResult {
  const base = netSalary2026Fixture;
  const benefit = body.companyCarBenefitMonthlyCents ?? 0;
  const notices: NonNullable<NetSalaryResult['notices']> = [];
  let socialInsurance = base.socialInsurance;
  let employer = base.employer;
  if (body.healthInsurance.type === 'PRIVATE') {
    const premium = body.healthInsurance.privateMonthlyPremiumCents ?? 0;
    const care = body.healthInsurance.privateMonthlyCarePremiumCents ?? 0;
    const subsidy = body.healthInsurance.employerSubsidy !== false;
    const subsidyHealth = subsidy ? Math.round((premium - care) / 2) : 0;
    const subsidyCare = subsidy ? Math.round(care / 2) : 0;
    const privatePremiumCents = premium - subsidyHealth - subsidyCare;
    socialInsurance = {
      healthCents: 0,
      careCents: 0,
      privatePremiumCents,
      pensionCents: base.socialInsurance.pensionCents,
      unemploymentCents: base.socialInsurance.unemploymentCents,
      totalCents:
        base.socialInsurance.pensionCents + base.socialInsurance.unemploymentCents + privatePremiumCents,
    };
    employer = {
      ...base.employer,
      healthCents: 0,
      careCents: 0,
      employerSubsidyHealthCents: subsidyHealth,
      employerSubsidyCareCents: subsidyCare,
    };
    notices.push({
      code: 'PKV_SELF_PAYER',
      message:
        'Zahlst du die PKV-Prämie selbst, überweist der Arbeitgeber zusätzlich die volle Prämie (Eigenanteil plus Zuschuss).',
    });
  }
  if (body.federalState === 'BE' && body.year <= 2024 && body.pensionLegalArea === undefined) {
    notices.push({ code: 'LEGAL_AREA_ASSUMED', message: 'Berlin: Rechtskreis West angenommen.' });
  }
  return {
    ...base,
    year: body.year,
    month: body.month ?? 12,
    payPeriod: body.payPeriod,
    taxableGrossCents: base.grossCents + benefit,
    socialInsurance,
    employer,
    payoutCents: base.netCents - benefit,
    papVersion: `Lohnsteuer${body.year}`,
    notices,
  };
}

/** Kurve passend zur Basisanfrage: geldwerter Vorteil senkt die Auszahlung, PKV ersetzt KV/PV. */
export function curveFor(base: NetSalaryRequest): NetSalaryCurve {
  const curve = curveFixture();
  const benefit = base.companyCarBenefitMonthlyCents ?? 0;
  const pkv = base.healthInsurance.type === 'PRIVATE';
  return {
    ...curve,
    points: curve.points.map((p) => {
      const m = { ...p.monthly };
      if (pkv) {
        const privatePremiumCents = 30_000;
        m.netCents = m.netCents + m.healthCents + m.careCents - privatePremiumCents;
        m.healthCents = 0;
        m.careCents = 0;
        m.privatePremiumCents = privatePremiumCents;
      }
      m.netCents += benefit > 0 ? Math.round(benefit * 0.6) : 0;
      m.payoutCents = m.netCents - benefit;
      return { ...p, monthly: m };
    }),
  };
}

export function validationProblem(field: string, message: string): Problem {
  return {
    type: 'https://steuernator3000.de/problems/validation-failed',
    title: 'Ungültige Eingabe',
    status: 400,
    code: 'VALIDATION_FAILED',
    errors: [{ field, message }],
  };
}
