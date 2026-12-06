import { describe, expect, it } from 'vitest';
import type { CurvePoint } from '../../../api/types';
import {
  areaPath,
  interpolate,
  linePath,
  linearScale,
  niceCeil,
  ruleOfThumbMonthlyNetCents,
  snapYearlyGross,
  stackCurve,
  ticks,
} from './curveGeometry';

const point = (
  yearly: number,
  net: number,
  pension: number,
  incomeTax: number,
  extra: Partial<CurvePoint['monthly']> = {},
): CurvePoint => ({
  yearlyGrossCents: yearly,
  monthly: {
    grossCents: Math.round(yearly / 12),
    netCents: net,
    payoutCents: net,
    incomeTaxCents: incomeTax,
    solidaritySurchargeCents: 0,
    churchTaxCents: 0,
    healthCents: 0,
    careCents: 0,
    pensionCents: pension,
    unemploymentCents: 0,
    ...extra,
  },
});

describe('linearScale', () => {
  it('bildet Domain auf Range ab und invertiert', () => {
    const x = linearScale([0, 100], [10, 210]);
    expect(x(0)).toBe(10);
    expect(x(50)).toBe(110);
    expect(x.invert(110)).toBe(50);
    const y = linearScale([0, 10], [100, 0]);
    expect(y(10)).toBe(0);
    expect(y.invert(25)).toBe(7.5);
  });
});

describe('stackCurve', () => {
  // Punkte bewusst unsortiert
  const points = [point(200, 60, 30, 10), point(0, 0, 0, 0), point(100, 70, 20, 10)];
  const stacked = stackCurve(points);

  it('sortiert nach Jahresbrutto und stapelt Auszahlung unten, dann die Abzüge', () => {
    expect(stacked.xs).toEqual([0, 100, 200]);
    expect(stacked.layers.map((l) => l.key)).toEqual([
      'payout',
      'benefit',
      'pension',
      'unemployment',
      'health',
      'care',
      'privatePremium',
      'incomeTax',
      'soli',
      'churchTax',
    ]);
    const [payout, benefit, pension] = stacked.layers;
    expect(payout?.lower).toEqual([0, 0, 0]);
    expect(payout?.upper).toEqual([0, 70, 60]);
    expect(benefit?.upper).toEqual([0, 70, 60]);
    expect(pension?.lower).toEqual([0, 70, 60]);
    expect(pension?.upper).toEqual([0, 90, 90]);
    const incomeTax = stacked.layers.find((l) => l.key === 'incomeTax');
    expect(incomeTax?.upper).toEqual([0, 100, 100]);
    expect(stacked.maxTotal).toBe(100);
  });

  it('markiert Schichten ohne Beträge als unsichtbar', () => {
    const visible = Object.fromEntries(stacked.layers.map((l) => [l.key, l.visible]));
    expect(visible).toMatchObject({
      payout: true,
      benefit: false,
      privatePremium: false,
      pension: true,
      incomeTax: true,
      churchTax: false,
      soli: false,
    });
  });
});

describe('stackCurve mit geldwertem Vorteil und PKV', () => {
  // Netto 80, davon 20 geldwerter Vorteil → Auszahlung 60; PKV-Eigenanteil 30 statt KV/PV
  const stacked = stackCurve([
    point(0, 0, 0, 0),
    point(100, 80, 20, 10, { payoutCents: 60, privatePremiumCents: 30, employmentType: 'REGULAR' }),
  ]);
  const layer = (key: string) => stacked.layers.find((l) => l.key === key);

  it('zeigt unten die Auszahlung und direkt darüber Netto − Auszahlung als eigene Fläche', () => {
    expect(layer('payout')?.upper).toEqual([0, 60]);
    expect(layer('benefit')?.lower).toEqual([0, 60]);
    expect(layer('benefit')?.upper).toEqual([0, 80]);
    expect(layer('benefit')?.visible).toBe(true);
    // Abzüge beginnen auf Höhe des Nettos
    expect(layer('pension')?.lower).toEqual([0, 80]);
  });

  it('stapelt den PKV-Eigenanteil als eigene Fläche, KV/PV bleiben leer', () => {
    expect(layer('privatePremium')?.visible).toBe(true);
    expect(layer('privatePremium')?.upper).toEqual([0, 130]);
    expect(layer('health')?.visible).toBe(false);
    expect(layer('care')?.visible).toBe(false);
    expect(stacked.maxTotal).toBe(140);
  });

  it('lässt die Vorteilsfläche nie unter null fallen, auch bei negativer Auszahlung', () => {
    const s = stackCurve([point(100, 10, 0, 0, { payoutCents: -40 })]);
    expect(s.layers[0]?.upper).toEqual([0]);
    expect(s.layers[1]?.upper).toEqual([10]);
  });
});

describe('areaPath / linePath', () => {
  const x = linearScale([0, 200], [0, 200]);
  const y = linearScale([0, 100], [100, 0]);

  it('erzeugt einen geschlossenen Pfad: Oberkante vorwärts, Unterkante rückwärts', () => {
    expect(areaPath([0, 100, 200], [0, 70, 60], [0, 90, 90], x, y)).toBe(
      'M0,100L100,10L200,10L200,40L100,30L0,100Z',
    );
  });

  it('liefert für leere Kurven einen leeren Pfad', () => {
    expect(areaPath([], [], [], x, y)).toBe('');
  });

  it('erzeugt eine offene Linie', () => {
    expect(linePath([0, 200], [0, 100], x, y)).toBe('M0,100L200,0');
  });
});

describe('Hilfsfunktionen', () => {
  it('Faustformel: 0,53 × Monatsbrutto + 502 €', () => {
    expect(ruleOfThumbMonthlyNetCents(0)).toBe(50_200);
    // 54.000 €/Jahr = 4.500 €/Monat → 0,53 × 4.500 + 502 = 2.887 €
    expect(ruleOfThumbMonthlyNetCents(5_400_000)).toBe(288_700);
  });

  it('niceCeil und ticks', () => {
    expect(niceCeil(1_830)).toBe(2_000);
    expect(niceCeil(230)).toBe(250);
    expect(niceCeil(0)).toBe(1);
    expect(ticks(1_000, 250)).toEqual([0, 250, 500, 750, 1_000]);
  });

  it('interpolate begrenzt auf den Rand und interpoliert linear', () => {
    expect(interpolate([0, 10, 20], [0, 100, 300], 15)).toBe(200);
    expect(interpolate([0, 10, 20], [0, 100, 300], -5)).toBe(0);
    expect(interpolate([0, 10, 20], [0, 100, 300], 99)).toBe(300);
    expect(interpolate([], [], 5)).toBe(0);
  });

  it('snapYearlyGross rastet auf 600 € ein und begrenzt', () => {
    expect(snapYearlyGross(5_420_000, 120_000, 13_000_000)).toBe(5_400_000);
    expect(snapYearlyGross(5_432_100, 120_000, 13_000_000)).toBe(5_460_000);
    expect(snapYearlyGross(-10, 120_000, 13_000_000)).toBe(120_000);
    expect(snapYearlyGross(99_000_000, 120_000, 13_000_000)).toBe(13_000_000);
  });
});
