import { describe, expect, it } from 'vitest';
import {
  CURVE_STEP_YEARLY_CENTS,
  CURVE_TO_YEARLY_CENTS,
  DEFAULT_FORM,
  changePayPeriod,
  defaultLegalArea,
  restoreForm,
  toCurveRequest,
  toNetSalaryRequest,
  validateForm,
  withYearlyGross,
  type CalculatorForm,
} from './formState';

const form = (patch: Partial<CalculatorForm> = {}): CalculatorForm => ({ ...DEFAULT_FORM, ...patch });

describe('toNetSalaryRequest', () => {
  it('bildet die Standardeingaben vollständig auf den Request ab', () => {
    expect(toNetSalaryRequest(form())).toEqual({
      year: 2026,
      month: 12,
      payPeriod: 'MONTHLY',
      grossCents: 450_000,
      taxClass: 1,
      childAllowanceFactor: 0,
      childrenUnder25: 0,
      parent: false,
      churchMember: false,
      federalState: 'NW',
      healthInsurance: { type: 'STATUTORY' },
      pensionInsured: true,
      unemploymentInsured: true,
    });
  });

  it('sendet den Zusatzbeitrag nur, wenn er eingegeben wurde', () => {
    const req = toNetSalaryRequest(form({ additionalContributionRatePercent: 2.5 }));
    expect(req?.healthInsurance).toEqual({ type: 'STATUTORY', additionalContributionRatePercent: 2.5 });
    const voluntary = toNetSalaryRequest(form({ healthInsuranceType: 'VOLUNTARY_STATUTORY' }));
    expect(voluntary?.healthInsurance).toEqual({ type: 'VOLUNTARY_STATUTORY' });
  });

  it('bildet die private Krankenversicherung mit Beitrag und Zuschuss ab', () => {
    const req = toNetSalaryRequest(
      form({
        healthInsuranceType: 'PRIVATE',
        additionalContributionRatePercent: 2.5,
        privateMonthlyPremiumCents: 65_000,
        privateMonthlyCarePremiumCents: 5_500,
        employerSubsidy: false,
      }),
    );
    expect(req?.healthInsurance).toEqual({
      type: 'PRIVATE',
      privateMonthlyPremiumCents: 65_000,
      privateMonthlyCarePremiumCents: 5_500,
      employerSubsidy: false,
    });
  });

  it('leitet die Elterneigenschaft aus Kindern ab und überträgt Kinderfreibeträge in 0,5-Schritten', () => {
    const req = toNetSalaryRequest(form({ childAllowanceFactor: 1.5, childrenUnder25: 2 }));
    expect(req).toMatchObject({ childAllowanceFactor: 1.5, childrenUnder25: 2, parent: true });
    expect(toNetSalaryRequest(form({ parent: true }))?.parent).toBe(true);
  });

  it('sendet optionale Felder nur, wenn sie gesetzt sind', () => {
    const req = toNetSalaryRequest(
      form({
        companyCarBenefitMonthlyCents: 45_000,
        annualTaxAllowanceCents: 120_000,
        taxClass: 4,
        factor: 0.912,
      }),
    );
    expect(req).toMatchObject({
      companyCarBenefitMonthlyCents: 45_000,
      annualTaxAllowanceCents: 120_000,
      taxClass: 4,
      factor: 0.912,
    });
    // Faktor nur bei Steuerklasse IV
    expect(toNetSalaryRequest(form({ taxClass: 3, factor: 0.912 }))).not.toHaveProperty('factor');
  });

  it('sendet das Geburtsjahr nur, wenn es eingegeben wurde (sonst nimmt die API 30 Jahre)', () => {
    expect(toNetSalaryRequest(form())).not.toHaveProperty('birthYear');
    expect(toNetSalaryRequest(form())).not.toHaveProperty('age');
    expect(toNetSalaryRequest(form({ birthYear: 1960 }))).toMatchObject({ birthYear: 1960 });
    expect(validateForm(form({ birthYear: 1899 }))).toHaveProperty('birthYear');
    expect(validateForm(form({ birthYear: 2016 }))).toHaveProperty('birthYear');
    expect(toNetSalaryRequest(form({ birthYear: Number.NaN }))).toBeNull();
  });

  it('sendet den Rechtskreis nur bis 2024 und nur, wenn er abweichend gewählt wurde', () => {
    expect(defaultLegalArea('SN')).toBe('EAST');
    expect(defaultLegalArea('BE')).toBe('WEST');
    expect(defaultLegalArea('NW')).toBe('WEST');
    expect(toNetSalaryRequest(form({ year: 2024 }))).not.toHaveProperty('pensionLegalArea');
    expect(toNetSalaryRequest(form({ year: 2024, pensionLegalArea: 'EAST' }))).toMatchObject({
      pensionLegalArea: 'EAST',
    });
    expect(toNetSalaryRequest(form({ year: 2025, pensionLegalArea: 'EAST' }))).not.toHaveProperty(
      'pensionLegalArea',
    );
  });

  it('verlangt bei PKV mit Arbeitgeberzuschuss den PV-Anteil', () => {
    const pkv = form({ healthInsuranceType: 'PRIVATE', privateMonthlyCarePremiumCents: null });
    expect(validateForm(pkv).privateMonthlyCarePremiumCents).toMatch(/Pflegepflichtversicherung angeben/);
    expect(toNetSalaryRequest(pkv)).toBeNull();
    // ohne Zuschuss optional
    expect(toNetSalaryRequest({ ...pkv, employerSubsidy: false })?.healthInsurance).toEqual({
      type: 'PRIVATE',
      privateMonthlyPremiumCents: 65_000,
      employerSubsidy: false,
    });
    // größer als der Gesamtbeitrag
    expect(validateForm({ ...pkv, privateMonthlyCarePremiumCents: 70_000 })).toHaveProperty(
      'privateMonthlyCarePremiumCents',
    );
    // gesetzlich versichert: keine Prüfung
    expect(validateForm(form({ privateMonthlyCarePremiumCents: null }))).toEqual({});
  });

  it('prüft den Faktor nur bei Steuerklasse IV', () => {
    expect(validateForm(form({ taxClass: 4, factor: 1.2 }))).toHaveProperty('factor');
    expect(validateForm(form({ taxClass: 1, factor: 1.2 }))).toEqual({});
  });

  it('liefert null bei ungültiger Eingabe (keine Anfrage)', () => {
    expect(toNetSalaryRequest(form({ grossCents: -1 }))).toBeNull();
    expect(toNetSalaryRequest(form({ childAllowanceFactor: 0.3 }))).toBeNull();
    expect(validateForm(form({ additionalContributionRatePercent: 12 }))).toHaveProperty(
      'additionalContributionRatePercent',
    );
  });
});

describe('toCurveRequest', () => {
  it('fragt 0–130.000 € in 1.000-€-Schritten an, unabhängig vom gewählten Brutto', () => {
    const a = toCurveRequest(form({ grossCents: 300_000 }));
    const b = toCurveRequest(form({ grossCents: 700_000, payPeriod: 'YEARLY' }));
    expect(a).toEqual(b);
    expect(a).toMatchObject({
      fromYearlyGrossCents: 0,
      toYearlyGrossCents: CURVE_TO_YEARLY_CENTS,
      stepYearlyGrossCents: CURVE_STEP_YEARLY_CENTS,
      baseRequest: { year: 2026, taxClass: 1, payPeriod: 'MONTHLY', grossCents: 0 },
    });
    expect(CURVE_TO_YEARLY_CENTS).toBe(13_000_000);
    expect(CURVE_STEP_YEARLY_CENTS).toBe(100_000);
  });
});

describe('Zeitraum und Scrubben', () => {
  it('rechnet das Brutto beim Wechsel Monat ↔ Jahr um', () => {
    const yearly = changePayPeriod(form({ grossCents: 450_000 }), 'YEARLY');
    expect(yearly.grossCents).toBe(5_400_000);
    expect(changePayPeriod(yearly, 'MONTHLY').grossCents).toBe(450_000);
  });

  it('setzt das Brutto aus einem Jahresbetrag', () => {
    expect(withYearlyGross(form(), 6_000_000).grossCents).toBe(500_000);
    expect(withYearlyGross(form({ payPeriod: 'YEARLY' }), 6_000_000).grossCents).toBe(6_000_000);
  });
});

describe('restoreForm', () => {
  it('übernimmt nur passende Werte und fällt sonst auf Standardwerte zurück', () => {
    expect(restoreForm({ ...DEFAULT_FORM, taxClass: 3, factor: null, foo: 1 })).toEqual({
      ...DEFAULT_FORM,
      taxClass: 3,
    });
    expect(restoreForm({ grossCents: 'viel' })).toEqual(DEFAULT_FORM);
    expect(restoreForm(null)).toEqual(DEFAULT_FORM);
    expect(restoreForm({ year: 1999 })).toEqual(DEFAULT_FORM);
  });

  it('übernimmt Geburtsjahr, Rechtskreis und PKV ohne PV-Anteil', () => {
    const saved = {
      ...DEFAULT_FORM,
      birthYear: 1975,
      pensionLegalArea: 'EAST',
      healthInsuranceType: 'PRIVATE',
      privateMonthlyCarePremiumCents: null,
      age: 40, // Altbestand v1 – wird ignoriert
    };
    expect(restoreForm(saved)).toEqual({
      ...DEFAULT_FORM,
      birthYear: 1975,
      pensionLegalArea: 'EAST',
      healthInsuranceType: 'PRIVATE',
    });
    expect(restoreForm({ ...DEFAULT_FORM, pensionLegalArea: 'NORD' }).pensionLegalArea).toBeNull();
  });
});
