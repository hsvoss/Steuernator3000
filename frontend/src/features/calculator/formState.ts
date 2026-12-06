import type {
  FederalState,
  HealthInsurance,
  HealthInsuranceType,
  NetSalaryCurveRequest,
  PensionLegalArea,
  NetSalaryRequest,
  PayPeriod,
} from '../../api/types';

/**
 * Formularzustand des Rechners. Geld immer in ganzzahligen Cent.
 * `grossCents` bezieht sich auf den gewählten Zeitraum (`payPeriod`).
 */
export interface CalculatorForm {
  year: number;
  month: number;
  payPeriod: PayPeriod;
  grossCents: number;
  taxClass: TaxClass;
  /** Faktor beim Faktorverfahren (nur Steuerklasse IV); `null` = kein Faktorverfahren. */
  factor: number | null;
  childAllowanceFactor: number;
  childrenUnder25: number;
  /** Elterneigenschaft auch ohne Kinder unter 25 (§ 55 Abs. 3 SGB XI). */
  parent: boolean;
  /** Geburtsjahr; `null` = leer (Backend rechnet mit 30 Jahren). */
  birthYear: number | null;
  /**
   * Rechtskreis RV/AV (nur bis 2024 wirksam); `null` = Standard aus dem Bundesland (vom Backend abgeleitet).
   */
  pensionLegalArea: PensionLegalArea | null;
  churchMember: boolean;
  federalState: FederalState;
  healthInsuranceType: HealthInsuranceType;
  /** `null` = durchschnittlicher Zusatzbeitrag des Jahres (Feld wird nicht gesendet). */
  additionalContributionRatePercent: number | null;
  privateMonthlyPremiumCents: number;
  privateMonthlyCarePremiumCents: number | null;
  employerSubsidy: boolean;
  pensionInsured: boolean;
  unemploymentInsured: boolean;
  companyCarBenefitMonthlyCents: number;
  annualTaxAllowanceCents: number;
}

export type TaxClass = 1 | 2 | 3 | 4 | 5 | 6;

export const MIN_YEAR = 2020;
export const MAX_YEAR = 2027;
export const MAX_GROSS_CENTS = 10_000_000_000;
export const MIN_BIRTH_YEAR = 1900;
export const MAX_BIRTH_YEAR = 2015;
/** Letztes Jahr mit getrennten Rechengrößen West/Ost in RV/AV. */
export const LAST_YEAR_WITH_LEGAL_AREAS = 2024;

const EAST_STATES: readonly FederalState[] = ['BB', 'MV', 'SN', 'ST', 'TH'];

/** Standard-Rechtskreis laut API: BB, MV, SN, ST, TH → Ost; alle übrigen (auch Berlin) → West. */
export function defaultLegalArea(state: FederalState): PensionLegalArea {
  return EAST_STATES.includes(state) ? 'EAST' : 'WEST';
}

/** Rechtskreis-Auswahl nur anzeigen/senden, solange es BBG West/Ost gibt (bis 2024). */
export function hasLegalAreas(year: number): boolean {
  return year <= LAST_YEAR_WITH_LEGAL_AREAS;
}

/** Kurvenbereich: 0 – 130.000 € Jahresbrutto in Schritten von 1.000 €. */
export const CURVE_FROM_YEARLY_CENTS = 0;
export const CURVE_TO_YEARLY_CENTS = 13_000_000;
export const CURVE_STEP_YEARLY_CENTS = 100_000;

export const DEFAULT_FORM: CalculatorForm = {
  year: 2026,
  month: 12,
  payPeriod: 'MONTHLY',
  grossCents: 450_000,
  taxClass: 1,
  factor: null,
  childAllowanceFactor: 0,
  childrenUnder25: 0,
  parent: false,
  birthYear: null,
  pensionLegalArea: null,
  churchMember: false,
  federalState: 'NW',
  healthInsuranceType: 'STATUTORY',
  additionalContributionRatePercent: null,
  privateMonthlyPremiumCents: 65_000,
  privateMonthlyCarePremiumCents: null,
  employerSubsidy: true,
  pensionInsured: true,
  unemploymentInsured: true,
  companyCarBenefitMonthlyCents: 0,
  annualTaxAllowanceCents: 0,
};

export type FormErrors = Partial<Record<keyof CalculatorForm, string>>;

/** Clientseitige Plausibilitätsprüfung entlang der Schema-Grenzen aus `openapi.yaml`. */
export function validateForm(form: CalculatorForm): FormErrors {
  const errors: FormErrors = {};
  const isInt = Number.isSafeInteger;
  if (!isInt(form.year) || form.year < MIN_YEAR || form.year > MAX_YEAR)
    errors.year = `Jahr zwischen ${MIN_YEAR} und ${MAX_YEAR} wählen.`;
  if (!isInt(form.month) || form.month < 1 || form.month > 12) errors.month = 'Monat 1–12 wählen.';
  if (!isInt(form.grossCents) || form.grossCents < 0 || form.grossCents > MAX_GROSS_CENTS)
    errors.grossCents = 'Bitte ein Bruttogehalt zwischen 0 und 100 Mio. € eingeben.';
  if (
    form.birthYear !== null &&
    (!isInt(form.birthYear) || form.birthYear < MIN_BIRTH_YEAR || form.birthYear > MAX_BIRTH_YEAR)
  )
    errors.birthYear = `Geburtsjahr zwischen ${MIN_BIRTH_YEAR} und ${MAX_BIRTH_YEAR}.`;
  if (
    form.childAllowanceFactor < 0 ||
    form.childAllowanceFactor > 20 ||
    (form.childAllowanceFactor * 2) % 1 !== 0
  )
    errors.childAllowanceFactor = 'Kinderfreibeträge in Schritten von 0,5.';
  if (!isInt(form.childrenUnder25) || form.childrenUnder25 < 0 || form.childrenUnder25 > 20)
    errors.childrenUnder25 = 'Anzahl Kinder 0–20.';
  if (
    form.additionalContributionRatePercent !== null &&
    (form.additionalContributionRatePercent < 0 || form.additionalContributionRatePercent > 10)
  )
    errors.additionalContributionRatePercent = 'Zusatzbeitrag zwischen 0 und 10 %.';
  // Faktor wird nur bei Steuerklasse IV gesendet – sonst nicht prüfen (Feld ist dann ausgeblendet).
  if (form.taxClass === 4 && form.factor !== null && (form.factor < 0.001 || form.factor > 0.999))
    errors.factor = 'Faktor zwischen 0,001 und 0,999.';
  if (form.healthInsuranceType === 'PRIVATE') {
    if (form.privateMonthlyCarePremiumCents === null) {
      // Getrennte Höchstzuschüsse KV/PV (ADR 0005 Nr. 11): ohne PV-Anteil lehnt die API mit 400 ab.
      if (form.employerSubsidy)
        errors.privateMonthlyCarePremiumCents =
          'Bitte den Anteil der Pflegepflichtversicherung angeben – nötig für den Arbeitgeberzuschuss.';
    } else if (form.privateMonthlyCarePremiumCents > form.privateMonthlyPremiumCents) {
      errors.privateMonthlyCarePremiumCents = 'Pflegeanteil darf den Gesamtbeitrag nicht übersteigen.';
    }
  }
  return errors;
}

function healthInsurance(form: CalculatorForm): HealthInsurance {
  if (form.healthInsuranceType === 'PRIVATE') {
    return {
      type: 'PRIVATE',
      privateMonthlyPremiumCents: form.privateMonthlyPremiumCents,
      ...(form.privateMonthlyCarePremiumCents !== null && {
        privateMonthlyCarePremiumCents: form.privateMonthlyCarePremiumCents,
      }),
      employerSubsidy: form.employerSubsidy,
    };
  }
  return {
    type: form.healthInsuranceType,
    ...(form.additionalContributionRatePercent !== null && {
      additionalContributionRatePercent: form.additionalContributionRatePercent,
    }),
  };
}

/** Formular → `NetSalaryRequest`. Liefert `null`, wenn die Eingaben ungültig sind (dann keine Anfrage). */
export function toNetSalaryRequest(form: CalculatorForm): NetSalaryRequest | null {
  if (Object.keys(validateForm(form)).length > 0) return null;
  const request: NetSalaryRequest = {
    year: form.year,
    month: form.month,
    payPeriod: form.payPeriod,
    grossCents: form.grossCents,
    taxClass: form.taxClass,
    childAllowanceFactor: form.childAllowanceFactor,
    childrenUnder25: form.childrenUnder25,
    parent: form.parent || form.childrenUnder25 > 0 || form.childAllowanceFactor > 0,
    churchMember: form.churchMember,
    federalState: form.federalState,
    healthInsurance: healthInsurance(form),
    pensionInsured: form.pensionInsured,
    unemploymentInsured: form.unemploymentInsured,
  };
  if (form.birthYear !== null) request.birthYear = form.birthYear;
  if (form.pensionLegalArea !== null && hasLegalAreas(form.year))
    request.pensionLegalArea = form.pensionLegalArea;
  if (form.taxClass === 4 && form.factor !== null) request.factor = form.factor;
  if (form.companyCarBenefitMonthlyCents > 0)
    request.companyCarBenefitMonthlyCents = form.companyCarBenefitMonthlyCents;
  if (form.annualTaxAllowanceCents > 0) request.annualTaxAllowanceCents = form.annualTaxAllowanceCents;
  return request;
}

/**
 * Formular → `NetSalaryCurveRequest`. Das gewählte Brutto fließt bewusst nicht ein,
 * damit Slider und Scrubben die Kurve nicht neu laden.
 */
export function toCurveRequest(form: CalculatorForm): NetSalaryCurveRequest | null {
  const baseRequest = toNetSalaryRequest({ ...form, payPeriod: 'MONTHLY', grossCents: 0 });
  if (baseRequest === null) return null;
  return {
    baseRequest,
    fromYearlyGrossCents: CURVE_FROM_YEARLY_CENTS,
    toYearlyGrossCents: CURVE_TO_YEARLY_CENTS,
    stepYearlyGrossCents: CURVE_STEP_YEARLY_CENTS,
  };
}

/** Wechsel Monat ↔ Jahr rechnet das eingegebene Brutto um (×12 bzw. ÷12 auf Cent gerundet). */
export function changePayPeriod(form: CalculatorForm, payPeriod: PayPeriod): CalculatorForm {
  if (form.payPeriod === payPeriod) return form;
  const grossCents = payPeriod === 'YEARLY' ? form.grossCents * 12 : Math.round(form.grossCents / 12);
  return { ...form, payPeriod, grossCents };
}

/** Jahresbrutto des Formulars (für die Markierung in der Grafik). */
export function yearlyGrossCents(form: Pick<CalculatorForm, 'payPeriod' | 'grossCents'>): number {
  return form.payPeriod === 'YEARLY' ? form.grossCents : form.grossCents * 12;
}

/** Setzt das Brutto aus einem Jahresbetrag (Scrubben in der Grafik). */
export function withYearlyGross(form: CalculatorForm, yearlyCents: number): CalculatorForm {
  const grossCents = form.payPeriod === 'YEARLY' ? yearlyCents : Math.round(yearlyCents / 12);
  return grossCents === form.grossCents ? form : { ...form, grossCents };
}

/** Felder, die `null` sein dürfen, und der Typ ihres Nicht-null-Werts. */
const NULLABLE_FIELDS: Partial<Record<keyof CalculatorForm, 'number' | 'legalArea'>> = {
  factor: 'number',
  additionalContributionRatePercent: 'number',
  privateMonthlyCarePremiumCents: 'number',
  birthYear: 'number',
  pensionLegalArea: 'legalArea',
};

/**
 * Übernimmt gespeicherte Werte nur, wenn Typ und Schlüssel passen.
 * Ein fehlender PV-Anteil bei PKV ist kein Grund zum Verwerfen – er wird im Formular angemahnt.
 */
export function restoreForm(saved: unknown): CalculatorForm {
  if (typeof saved !== 'object' || saved === null) return DEFAULT_FORM;
  const result: Record<string, unknown> = { ...DEFAULT_FORM };
  for (const [key, defaultValue] of Object.entries(DEFAULT_FORM)) {
    const value = (saved as Record<string, unknown>)[key];
    if (value === undefined) continue;
    const nullable = NULLABLE_FIELDS[key as keyof CalculatorForm];
    const ok =
      nullable === undefined
        ? typeof value === typeof defaultValue
        : value === null ||
          (nullable === 'number' ? typeof value === 'number' : value === 'WEST' || value === 'EAST');
    if (ok) result[key] = value;
  }
  const form = result as unknown as CalculatorForm;
  const blocking = Object.keys(validateForm(form)).filter((k) => k !== 'privateMonthlyCarePremiumCents');
  return blocking.length > 0 ? DEFAULT_FORM : form;
}
