import { useMemo, useRef, type PointerEvent } from 'react';
import type { NetSalaryCurve, PensionLegalArea, YearParameters } from '../../../api/types';
import { formatEuro, formatThousands } from '../../../lib/format';
import { useElementSize } from '../../../lib/useElementSize';
import { BENEFIT_COLOR, DEDUCTIONS, PAYOUT_COLOR, type DeductionKey } from '../deductions';
import { CURVE_FROM_YEARLY_CENTS, CURVE_TO_YEARLY_CENTS } from '../formState';
import {
  areaPath,
  interpolate,
  linearScale,
  niceCeil,
  ruleOfThumbMonthlyNetCents,
  snapYearlyGross,
  stackCurve,
  ticks,
  type LayerKey,
} from './curveGeometry';

interface NetCurveChartProps {
  curve: NetSalaryCurve | undefined;
  parameters: YearParameters | undefined;
  /** Wirksamer Rechtskreis RV/AV (bis 2024) – wählt die BBG-Linie West bzw. Ost. */
  legalArea: PensionLegalArea;
  selectedYearlyGrossCents: number;
  /** Exakte Monatsbeträge der Einzelberechnung für die Beschriftung der Markierung (falls vorhanden). */
  selectedMonthly: { netCents: number; payoutCents: number } | undefined;
  onScrub: (yearlyGrossCents: number) => void;
  status: 'loading' | 'error' | 'ready';
  errorMessage?: string;
}

const MARGIN = { top: 14, right: 16, bottom: 30, left: 58 };
const RULE_COLOR = '#ff3b30';
/** Kleinstes per Scrubben wählbares Jahresbrutto (1.200 € = 100 € pro Monat). */
const MIN_SCRUB_YEARLY_CENTS = 120_000;

const LAYER_COLOR: Record<LayerKey, string> = {
  payout: PAYOUT_COLOR,
  benefit: BENEFIT_COLOR,
  ...Object.fromEntries(DEDUCTIONS.map((d) => [d.key, d.color])),
} as Record<LayerKey, string>;

const LEGEND_TAX: readonly DeductionKey[] = ['churchTax', 'soli', 'incomeTax'];
const LEGEND_SOCIAL: readonly DeductionKey[] = [
  'privatePremium',
  'care',
  'health',
  'unemployment',
  'pension',
];

interface BbgLine {
  yearly: number;
  label: string;
  title: string;
}

/** BBG-Linien aus den Rechengrößen; Tooltip mit Monatswert, ggf. „vorläufig“ und Höchstzuschuss PKV. */
function bbgLines(
  parameters: YearParameters | undefined,
  legalArea: PensionLegalArea,
  xMax: number,
): BbgLine[] {
  if (!parameters) return [];
  const provisional = new Set(parameters.provisionalFields ?? []);
  const mark = (field: keyof YearParameters) => (provisional.has(field) ? ' (vorläufig)' : '');
  const lines: (BbgLine | null)[] = [];
  const kv = parameters.contributionCeilingHealthCareMonthlyCents;
  if (kv !== undefined) {
    const subsidy = [
      parameters.maxEmployerSubsidyHealthMonthlyCents !== undefined &&
        `KV ${formatEuro(parameters.maxEmployerSubsidyHealthMonthlyCents)}${mark('maxEmployerSubsidyHealthMonthlyCents')}`,
      parameters.maxEmployerSubsidyCareMonthlyCents !== undefined &&
        `PV ${formatEuro(parameters.maxEmployerSubsidyCareMonthlyCents)}${mark('maxEmployerSubsidyCareMonthlyCents')}`,
    ].filter(Boolean);
    lines.push({
      yearly: kv * 12,
      label: 'BBG KV/PV',
      title:
        `Beitragsbemessungsgrenze Kranken-/Pflegeversicherung: ${formatEuro(kv, 0)} pro Monat` +
        mark('contributionCeilingHealthCareMonthlyCents') +
        (subsidy.length > 0
          ? `. Höchstzuschuss des Arbeitgebers zur PKV: ${subsidy.join(', ')} pro Monat`
          : ''),
    });
  }
  const east = parameters.contributionCeilingPensionEastMonthlyCents;
  const useEast = legalArea === 'EAST' && east !== undefined;
  const rv = useEast ? east : parameters.contributionCeilingPensionMonthlyCents;
  if (rv !== undefined) {
    const field = useEast
      ? 'contributionCeilingPensionEastMonthlyCents'
      : 'contributionCeilingPensionMonthlyCents';
    lines.push({
      yearly: rv * 12,
      label: useEast ? 'BBG RV/AV Ost' : 'BBG RV/AV',
      title: `Beitragsbemessungsgrenze Renten-/Arbeitslosenversicherung${useEast ? ' (Ost)' : ''}: ${formatEuro(rv, 0)} pro Monat${mark(field)}`,
    });
  }
  return lines.filter((b): b is BbgLine => b !== null && b.yearly <= xMax);
}

export function NetCurveChart({
  curve,
  parameters,
  legalArea,
  selectedYearlyGrossCents,
  selectedMonthly,
  onScrub,
  status,
  errorMessage,
}: NetCurveChartProps) {
  const [figRef, { width, height }] = useElementSize<HTMLDivElement>();
  const scrubbing = useRef(false);
  const stacked = useMemo(() => (curve ? stackCurve(curve.points) : null), [curve]);
  const narrow = width < 520;

  const xMax = CURVE_TO_YEARLY_CENTS;
  const yStep = niceCeil(Math.max(stacked?.maxTotal ?? 0, 100_000) / 6);
  const yMax = Math.ceil(Math.max(stacked?.maxTotal ?? 0, 100_000) / yStep) * yStep;
  const x = linearScale(
    [CURVE_FROM_YEARLY_CENTS, xMax],
    [MARGIN.left, Math.max(MARGIN.left + 1, width - MARGIN.right)],
  );
  const y = linearScale([0, yMax], [Math.max(MARGIN.top + 1, height - MARGIN.bottom), MARGIN.top]);

  const scrubTo = (e: PointerEvent<SVGSVGElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    onScrub(snapYearlyGross(x.invert(e.clientX - rect.left), MIN_SCRUB_YEARLY_CENTS, xMax));
  };

  // Markierung auf der Oberkante der Auszahlung (blaue Fläche)
  const payoutLayer = stacked?.layers.find((l) => l.key === 'payout');
  const selX = Math.min(Math.max(selectedYearlyGrossCents, CURVE_FROM_YEARLY_CENTS), xMax);
  const selPayoutOnCurve = stacked && payoutLayer ? interpolate(stacked.xs, payoutLayer.upper, selX) : 0;
  const hasBenefit =
    selectedMonthly !== undefined && selectedMonthly.payoutCents !== selectedMonthly.netCents;
  const labelAmount = selectedMonthly?.payoutCents ?? selPayoutOnCurve;
  const labelRight = x(selX) > (width - MARGIN.right) * 0.6;
  const lines = bbgLines(parameters, legalArea, xMax);

  const legendItem = (key: LayerKey, label: string) => {
    const layer = stacked?.layers.find((l) => l.key === key);
    // Ohne Daten nur die üblichen Flächen zeigen; mit Daten nur die sichtbaren (z. B. PKV statt KV/PV).
    const optional = key === 'benefit' || key === 'privatePremium';
    if (stacked ? !layer?.visible : optional) return null;
    return (
      <li key={key}>
        <i className="sw" style={{ background: LAYER_COLOR[key] }} />
        {label}
      </li>
    );
  };
  const byKey = (key: LayerKey) => DEDUCTIONS.find((d) => d.key === key);

  return (
    <div className="chartwrap">
      <div className="fig" ref={figRef}>
        {status === 'error' && (
          <p className="chart-msg">{errorMessage ?? 'Die Grafik konnte nicht geladen werden.'}</p>
        )}
        {status === 'loading' && !stacked && <p className="chart-msg">Grafik wird geladen …</p>}
        {stacked && width > 0 && height > 0 && (
          <svg
            role="img"
            aria-label="Aufteilung des Bruttogehalts nach Höhe des Jahresbruttos: Auszahlung und Abzüge pro Monat"
            width={width}
            height={height}
            className={status === 'loading' ? 'stale' : undefined}
            onPointerDown={(e) => {
              scrubbing.current = true;
              e.currentTarget.setPointerCapture?.(e.pointerId);
              scrubTo(e);
            }}
            onPointerMove={(e) => {
              if (scrubbing.current) scrubTo(e);
            }}
            onPointerUp={() => (scrubbing.current = false)}
            onPointerCancel={() => (scrubbing.current = false)}
          >
            {/* Achsen */}
            {ticks(xMax, narrow ? 4_000_000 : 2_000_000).map((v) => (
              <text key={`x${v}`} x={x(v)} y={height - 10} textAnchor="middle">
                {formatThousands(v)}
              </text>
            ))}
            {ticks(yMax, narrow ? yStep * 2 : yStep).map((v) => (
              <text key={`y${v}`} x={MARGIN.left - 8} y={y(v) + 4} textAnchor="end">
                {new Intl.NumberFormat('de-DE').format(v / 100)}
              </text>
            ))}

            {/* Gestapelte Flächen */}
            {stacked.layers
              .filter((l) => l.visible)
              .map((l) => (
                <path
                  key={l.key}
                  data-layer={l.key}
                  d={areaPath(stacked.xs, l.lower, l.upper, x, y)}
                  fill={LAYER_COLOR[l.key]}
                  stroke="var(--card)"
                  strokeWidth={0.75}
                />
              ))}

            {/* Hilfslinien */}
            {ticks(yMax, yStep)
              .slice(1)
              .map((v) => (
                <line
                  key={`g${v}`}
                  x1={MARGIN.left}
                  x2={width - MARGIN.right}
                  y1={y(v)}
                  y2={y(v)}
                  stroke="var(--card)"
                  strokeWidth={0.75}
                  opacity={0.55}
                />
              ))}

            {/* Beitragsbemessungsgrenzen */}
            {lines.map((b, k) => (
              <g key={b.label} data-testid="bbg-line">
                <title>{b.title}</title>
                <line
                  x1={x(b.yearly)}
                  x2={x(b.yearly)}
                  y1={MARGIN.top}
                  y2={height - MARGIN.bottom}
                  stroke="var(--ink)"
                  strokeDasharray="3 4"
                  opacity={0.55}
                />
                <text
                  x={x(b.yearly) - 6}
                  y={MARGIN.top + 14 + k * 18}
                  textAnchor="end"
                  style={{ fill: 'var(--ink)' }}
                >
                  {narrow ? b.label : `${b.label} ${formatEuro(b.yearly, 0)}`}
                </text>
              </g>
            ))}

            {/* Faustformel 0,53 × Brutto + 502 € */}
            <line
              data-testid="rule-of-thumb"
              x1={x(CURVE_FROM_YEARLY_CENTS)}
              y1={y(ruleOfThumbMonthlyNetCents(CURVE_FROM_YEARLY_CENTS))}
              x2={x(xMax)}
              y2={y(ruleOfThumbMonthlyNetCents(xMax))}
              stroke={RULE_COLOR}
              strokeWidth={1}
              strokeDasharray="5 4"
            />

            {/* Achsentitel */}
            <text
              transform={`translate(14 ${(MARGIN.top + height - MARGIN.bottom) / 2}) rotate(-90)`}
              textAnchor="middle"
            >
              € pro Monat
            </text>
            <text x={width - MARGIN.right} y={height - 10} textAnchor="end" style={{ fill: 'var(--ink)' }}>
              Brutto/Jahr
            </text>

            {/* Gewähltes Gehalt */}
            <g data-testid="selection">
              <line
                x1={x(selX)}
                x2={x(selX)}
                y1={MARGIN.top}
                y2={height - MARGIN.bottom}
                stroke="var(--ink)"
                strokeWidth={1.5}
              />
              <circle
                cx={x(selX)}
                cy={y(selPayoutOnCurve)}
                r={6}
                fill="var(--card)"
                stroke="var(--ink)"
                strokeWidth={2}
              />
              <text
                x={labelRight ? x(selX) - 8 : x(selX) + 8}
                y={y(selPayoutOnCurve) - 30}
                textAnchor={labelRight ? 'end' : 'start'}
              >
                {formatEuro(selectedYearlyGrossCents, 0)} brutto/Jahr
              </text>
              <text
                x={labelRight ? x(selX) - 8 : x(selX) + 8}
                y={y(selPayoutOnCurve) - 12}
                textAnchor={labelRight ? 'end' : 'start'}
                style={{ fill: 'var(--ink)', fontWeight: 600 }}
              >
                {hasBenefit ? 'Auszahlung' : 'Netto'} {formatEuro(labelAmount, 0)}/Monat
              </text>
            </g>
          </svg>
        )}
      </div>
      <ul className="chartleg" aria-label="Legende">
        <li className="grp">Steuern</li>
        {LEGEND_TAX.map((k) => legendItem(k, byKey(k)?.label ?? k))}
        <li className="grp">Sozialversicherung</li>
        {LEGEND_SOCIAL.map((k) => legendItem(k, byKey(k)?.label ?? k))}
        <li className="grp">Netto</li>
        {legendItem('benefit', 'Geldwerter Vorteil (nicht ausgezahlt)')}
        {legendItem('payout', 'Auszahlung')}
        <li>
          <i className="sw sw-line" style={{ borderTopColor: RULE_COLOR }} />
          Faustformel (0,53 × Brutto + 502 €)
        </li>
      </ul>
    </div>
  );
}
