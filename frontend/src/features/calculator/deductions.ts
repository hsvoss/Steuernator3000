import type { CurvePointAmounts, NetSalaryResult } from '../../api/types';

/**
 * Abzugsarten in Stapelreihenfolge (unten → oben) für Balken, Grafik und Tabelle.
 * Reine Zuordnung von API-Feldern zu Beschriftung und Farbe – keine Berechnung.
 */
export type DeductionKey =
  'pension' | 'unemployment' | 'health' | 'care' | 'privatePremium' | 'incomeTax' | 'soli' | 'churchTax';
export type DeductionGroup = 'social' | 'tax';

/** Betragsfelder eines Kurvenpunkts (ohne `employmentType`). */
export type CurveAmountField = {
  [K in keyof CurvePointAmounts]-?: NonNullable<CurvePointAmounts[K]> extends number ? K : never;
}[keyof CurvePointAmounts];

export interface DeductionDef {
  key: DeductionKey;
  label: string;
  shortLabel: string;
  color: string;
  group: DeductionGroup;
  curveField: CurveAmountField;
}

export const DEDUCTIONS: readonly DeductionDef[] = [
  {
    key: 'pension',
    label: 'Rentenversicherung',
    shortLabel: 'RV',
    color: 'var(--rv)',
    group: 'social',
    curveField: 'pensionCents',
  },
  {
    key: 'unemployment',
    label: 'Arbeitslosenversicherung',
    shortLabel: 'AV',
    color: 'var(--av)',
    group: 'social',
    curveField: 'unemploymentCents',
  },
  {
    key: 'health',
    label: 'Krankenversicherung',
    shortLabel: 'KV',
    color: 'var(--kv)',
    group: 'social',
    curveField: 'healthCents',
  },
  {
    key: 'care',
    label: 'Pflegeversicherung',
    shortLabel: 'PV',
    color: 'var(--pv)',
    group: 'social',
    curveField: 'careCents',
  },
  {
    // Bei PKV sind KV/PV 0; der Eigenanteil an der PKV-/PPV-Prämie ersetzt beide Flächen.
    key: 'privatePremium',
    label: 'PKV-Eigenanteil',
    shortLabel: 'PKV',
    color: 'var(--pkv)',
    group: 'social',
    curveField: 'privatePremiumCents',
  },
  {
    key: 'incomeTax',
    label: 'Lohnsteuer',
    shortLabel: 'LSt',
    color: 'var(--tax)',
    group: 'tax',
    curveField: 'incomeTaxCents',
  },
  {
    key: 'soli',
    label: 'Solidaritätszuschlag',
    shortLabel: 'Soli',
    color: 'var(--soli)',
    group: 'tax',
    curveField: 'solidaritySurchargeCents',
  },
  {
    key: 'churchTax',
    label: 'Kirchensteuer',
    shortLabel: 'KiSt',
    color: 'var(--kist)',
    group: 'tax',
    curveField: 'churchTaxCents',
  },
];

/** Auszahlung (unterste Fläche) und geldwerter Vorteil (Netto − Auszahlung). */
export const PAYOUT_COLOR = 'var(--blue)';
export const BENEFIT_COLOR = 'var(--benefit)';

/** Abzugsbeträge eines Ergebnisses je Art, in Cent (direkt aus der API-Antwort). */
export function deductionAmounts(result: NetSalaryResult): Record<DeductionKey, number> {
  return {
    pension: result.socialInsurance.pensionCents,
    unemployment: result.socialInsurance.unemploymentCents,
    health: result.socialInsurance.healthCents,
    care: result.socialInsurance.careCents,
    privatePremium: result.socialInsurance.privatePremiumCents ?? 0,
    incomeTax: result.taxes.incomeTaxCents,
    soli: result.taxes.solidaritySurchargeCents,
    churchTax: result.taxes.churchTaxCents,
  };
}

/** Geldwerter Vorteil des Zeitraums = Netto − Auszahlung (nicht ausgezahlt). Nie negativ. */
export function benefitCents(amounts: { netCents: number; payoutCents: number }): number {
  return Math.max(0, amounts.netCents - amounts.payoutCents);
}
