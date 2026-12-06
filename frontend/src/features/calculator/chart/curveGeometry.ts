import type { CurvePoint } from '../../../api/types';
import { DEDUCTIONS, benefitCents, type DeductionKey } from '../deductions';

/**
 * Reine Geometrie der Grafik „Wie viel vom Brutto bleibt“ – ohne DOM, damit testbar.
 * Einheiten: x = Jahresbrutto in Cent, y = Betrag pro Monat in Cent.
 */

export interface Margin {
  top: number;
  right: number;
  bottom: number;
  left: number;
}

export interface Scale {
  (value: number): number;
  invert(pixel: number): number;
  readonly domain: readonly [number, number];
  readonly range: readonly [number, number];
}

export function linearScale(domain: readonly [number, number], range: readonly [number, number]): Scale {
  const [d0, d1] = domain;
  const [r0, r1] = range;
  const k = d1 === d0 ? 0 : (r1 - r0) / (d1 - d0);
  const scale = ((value: number) => r0 + (value - d0) * k) as Scale;
  scale.invert = (pixel: number) => (k === 0 ? d0 : d0 + (pixel - r0) / k);
  Object.defineProperty(scale, 'domain', { value: domain });
  Object.defineProperty(scale, 'range', { value: range });
  return scale;
}

/** `payout` = Auszahlung (unten), `benefit` = geldwerter Vorteil (Netto − Auszahlung), dann die Abzüge. */
export type LayerKey = 'payout' | 'benefit' | DeductionKey;

export interface StackedLayer {
  key: LayerKey;
  /** Untere und obere Kante je Kurvenpunkt (Cent pro Monat). */
  lower: number[];
  upper: number[];
  /** `false`, wenn die Schicht überall 0 ist (z. B. keine Kirchensteuer) – wird dann nicht gezeichnet. */
  visible: boolean;
}

export interface StackedCurve {
  xs: number[];
  layers: StackedLayer[];
  /** Höchste Oberkante aller Schichten. */
  maxTotal: number;
}

/**
 * Stapelt Auszahlung (unten), darüber den geldwerten Vorteil (Netto − Auszahlung, nur falls vorhanden)
 * und die Abzüge in der Reihenfolge von `DEDUCTIONS`. Die Oberkante von `benefit` ist damit das Netto.
 */
export function stackCurve(points: readonly CurvePoint[]): StackedCurve {
  const sorted = [...points].sort((a, b) => a.yearlyGrossCents - b.yearlyGrossCents);
  const xs = sorted.map((p) => p.yearlyGrossCents);
  const series: { key: LayerKey; values: number[] }[] = [
    { key: 'payout', values: sorted.map((p) => Math.max(0, p.monthly.payoutCents)) },
    {
      // Oberkante = Netto (auch wenn die Auszahlung bei kleinem Brutto negativ würde)
      key: 'benefit',
      values: sorted.map((p) =>
        benefitCents({
          netCents: Math.max(0, p.monthly.netCents),
          payoutCents: Math.max(0, p.monthly.payoutCents),
        }),
      ),
    },
    ...DEDUCTIONS.map((d) => ({
      key: d.key,
      values: sorted.map((p) => Math.max(0, p.monthly[d.curveField] ?? 0)),
    })),
  ];
  let base = xs.map(() => 0);
  const layers = series.map(({ key, values }) => {
    const upper = base.map((b, i) => b + (values[i] ?? 0));
    const layer: StackedLayer = { key, lower: base, upper, visible: values.some((v) => v > 0) };
    base = upper;
    return layer;
  });
  return { xs, layers, maxTotal: base.reduce((m, v) => Math.max(m, v), 0) };
}

/** Geschlossener SVG-Pfad einer Fläche zwischen `lower` und `upper`. */
export function areaPath(
  xs: readonly number[],
  lower: readonly number[],
  upper: readonly number[],
  x: Scale,
  y: Scale,
): string {
  if (xs.length === 0) return '';
  const pt = (xv: number, yv: number) => `${round1(x(xv))},${round1(y(yv))}`;
  const top = xs.map((xv, i) => pt(xv, upper[i] ?? 0));
  const bottom = xs.map((xv, i) => pt(xv, lower[i] ?? 0)).reverse();
  return `M${top.join('L')}L${bottom.join('L')}Z`;
}

/** Offene Linie durch die Punkte (z. B. Oberkante Netto). */
export function linePath(xs: readonly number[], ys: readonly number[], x: Scale, y: Scale): string {
  return xs.map((xv, i) => `${i === 0 ? 'M' : 'L'}${round1(x(xv))},${round1(y(ys[i] ?? 0))}`).join('');
}

function round1(v: number): number {
  return Math.round(v * 10) / 10;
}

/** Rundet auf eine „schöne“ Achsgrenze (1, 2, 2,5, 5 × 10^n). */
export function niceCeil(value: number): number {
  if (value <= 0) return 1;
  const exp = 10 ** Math.floor(Math.log10(value));
  const f = value / exp;
  const nice = [1, 2, 2.5, 5, 10].find((n) => f <= n + 1e-9) ?? 10;
  return nice * exp;
}

/** Gleichmäßige Achsenteilung von 0 bis `max` (inklusive). */
export function ticks(max: number, step: number): number[] {
  const result: number[] = [];
  for (let v = 0; v <= max + 1e-9; v += step) result.push(v);
  return result;
}

/**
 * Faustformel für das monatliche Netto: 0,53 × Monatsbrutto + 502 €.
 * Nur als Orientierungslinie im Diagramm, nicht zur Berechnung.
 */
export function ruleOfThumbMonthlyNetCents(yearlyGrossCents: number): number {
  return Math.round((0.53 * yearlyGrossCents) / 12 + 50_200);
}

/** Lineare Interpolation in sortierten Stützstellen; außerhalb wird auf den Rand begrenzt. */
export function interpolate(xs: readonly number[], ys: readonly number[], x: number): number {
  const n = xs.length;
  if (n === 0) return 0;
  const first = xs[0] ?? 0;
  const last = xs[n - 1] ?? 0;
  if (x <= first) return ys[0] ?? 0;
  if (x >= last) return ys[n - 1] ?? 0;
  let hi = xs.findIndex((v) => v >= x);
  if (hi <= 0) hi = 1;
  const x0 = xs[hi - 1] ?? 0;
  const x1 = xs[hi] ?? 0;
  const y0 = ys[hi - 1] ?? 0;
  const y1 = ys[hi] ?? 0;
  return x1 === x0 ? y0 : y0 + ((y1 - y0) * (x - x0)) / (x1 - x0);
}

/** Rastet ein Jahresbrutto auf `step` Cent ein (Standard 600 € = 50 € pro Monat) und begrenzt es. */
export function snapYearlyGross(yearlyCents: number, min: number, max: number, step = 60_000): number {
  const clamped = Math.min(max, Math.max(min, yearlyCents));
  return Math.min(max, Math.round(clamped / step) * step);
}
