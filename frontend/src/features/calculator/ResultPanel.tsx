import { useRef, type Ref } from 'react';
import type { EmployerCosts, NetSalaryResult } from '../../api/types';
import type { ErrorMessage } from '../../api/errors';
import { formatDeduction, formatEuro, formatShare } from '../../lib/format';
import { useSpring, useSpringCallback } from '../../lib/spring';
import { BENEFIT_COLOR, DEDUCTIONS, PAYOUT_COLOR, benefitCents, deductionAmounts } from './deductions';
import { ErrorNotice } from './ErrorNotice';
import { NoticeList } from './NoticeList';

interface ResultPanelProps {
  result: NetSalaryResult | undefined;
  error: ErrorMessage | null;
  pending: boolean;
  netRef?: Ref<HTMLDivElement>;
}

const EMPLOYMENT_HINTS: Record<string, string> = {
  MINIJOB:
    'Minijob: Lohnsteuer in der Regel pauschal über den Arbeitgeber, Rentenversicherung mit Befreiungsmöglichkeit.',
  TRANSITION_ZONE: 'Übergangsbereich: reduzierte Arbeitnehmerbeiträge zur Sozialversicherung.',
};

/** Zusätzliche Arbeitgeberposten (nur wenn vom Server geliefert und ≠ 0). */
const EMPLOYER_EXTRAS: readonly [keyof EmployerCosts, string][] = [
  ['employerSubsidyHealthCents', 'Zuschuss zur PKV'],
  ['employerSubsidyCareCents', 'Zuschuss zur Pflegepflichtversicherung'],
  ['flatRateTaxCents', 'pauschale Lohnsteuer'],
];

/** Monats-/Jahreswerte aus dem Ergebnis ableiten (nur Anzeige: ×12 bzw. ÷12). */
function perMonthAndYear(cents: number, period: NetSalaryResult['payPeriod']): [number, number] {
  return period === 'YEARLY' ? [Math.round(cents / 12), cents] : [cents, cents * 12];
}

function BarSegment({ percent, color, label }: { percent: number; color: string; label: string }) {
  const ref = useRef<HTMLElement>(null);
  useSpringCallback(percent, (w) => {
    if (ref.current) ref.current.style.width = `${Math.max(0, w)}%`;
  });
  return <i ref={ref} style={{ background: color }} title={label} />;
}

export function ResultPanel({ result, error, pending, netRef }: ResultPanelProps) {
  const period = result?.payPeriod ?? 'MONTHLY';
  const perLabel = period === 'YEARLY' ? 'pro Jahr' : 'pro Monat';
  const animatedNet = useSpring(result?.netCents ?? 0);

  if (error) {
    return (
      <>
        <div className="lab result-lab">
          <span>Netto</span>
        </div>
        <ErrorNotice message={error} />
      </>
    );
  }
  if (!result) {
    return (
      <>
        <div className="lab result-lab">
          <span>Netto {perLabel}</span>
        </div>
        <div className="big big-pending" ref={netRef}>
          {pending ? 'Berechne …' : '–'}
        </div>
      </>
    );
  }

  const gross = result.taxableGrossCents ?? result.grossCents;
  const amounts = deductionAmounts(result);
  const rows = DEDUCTIONS.filter((d) => amounts[d.key] > 0 || d.key === 'incomeTax' || d.key === 'pension');
  const [netMonth, netYear] = perMonthAndYear(result.netCents, period);
  const benefit = benefitCents(result);
  const [payoutMonth, payoutYear] = perMonthAndYear(result.payoutCents, period);
  const notices = result.notices ?? [];
  const employmentType = result.appliedRates?.employmentType;
  // Beschäftigungsart nur selbst erläutern, wenn der Server dazu keinen Hinweis schickt
  const employmentHint =
    employmentType && !notices.some((n) => n.code === employmentType)
      ? EMPLOYMENT_HINTS[employmentType]
      : undefined;
  const employerExtras = EMPLOYER_EXTRAS.flatMap(([field, label]) => {
    const value = result.employer[field];
    return typeof value === 'number' && value !== 0 ? [{ field, label, value }] : [];
  });

  return (
    <>
      <div className="lab result-lab">
        <span>Netto {perLabel}</span>
        <small>{result.papVersion}</small>
      </div>
      <div className="big" ref={netRef} data-testid="net-amount">
        {formatEuro(Math.round(animatedNet), 0)}
      </div>
      <p className="visually-hidden" aria-live="polite" aria-atomic="true">
        Netto {perLabel}: {formatEuro(result.netCents)}
      </p>
      <div className="bigsub">
        <span>
          Brutto <b>{formatEuro(result.grossCents, 0)}</b>
        </span>
        <span>
          Sozialversicherung <b>{formatEuro(result.socialInsurance.totalCents, 0)}</b>
        </span>
        <span>
          Steuern <b>{formatEuro(result.taxes.totalCents, 0)}</b>
        </span>
        <span>
          Netto-Quote <b>{formatShare(result.netCents, gross)}</b>
        </span>
        {result.payoutCents !== result.netCents && (
          <span>
            Auszahlung <b>{formatEuro(result.payoutCents, 0)}</b>
          </span>
        )}
      </div>

      <div className="bar" aria-hidden="true">
        <BarSegment
          percent={gross > 0 ? (Math.max(0, result.payoutCents) / gross) * 100 : 0}
          color={PAYOUT_COLOR}
          label="Auszahlung"
        />
        <BarSegment
          percent={gross > 0 ? (benefit / gross) * 100 : 0}
          color={BENEFIT_COLOR}
          label="Geldwerter Vorteil"
        />
        {DEDUCTIONS.map((d) => (
          <BarSegment
            key={d.key}
            percent={gross > 0 ? (amounts[d.key] / gross) * 100 : 0}
            color={d.color}
            label={d.label}
          />
        ))}
      </div>
      <div className="scale" aria-hidden="true">
        <span>0 €</span>
        <span>{formatEuro(gross, 0)}</span>
      </div>

      <table className="legend">
        <caption className="visually-hidden">Abzüge und Netto</caption>
        <thead>
          <tr>
            <th scope="col">
              <span className="visually-hidden">Posten</span>
            </th>
            <th scope="col">Monat</th>
            <th scope="col">Jahr</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((d) => {
            const [m, y] = perMonthAndYear(amounts[d.key], period);
            return (
              <tr key={d.key}>
                <th scope="row">
                  <i className="dot" style={{ background: d.color }} aria-hidden="true" />
                  {d.label}
                  <em className="pct">{formatShare(amounts[d.key], gross)}</em>
                </th>
                <td>{formatDeduction(m)}</td>
                <td>{formatDeduction(y, 0)}</td>
              </tr>
            );
          })}
        </tbody>
        <tfoot>
          <tr className="t">
            <th scope="row">
              {benefit === 0 && <i className="dot" style={{ background: PAYOUT_COLOR }} aria-hidden="true" />}
              Netto
            </th>
            <td>{formatEuro(netMonth)}</td>
            <td>{formatEuro(netYear, 0)}</td>
          </tr>
          {benefit > 0 && (
            <tr className="t">
              <th scope="row">
                <i className="dot" style={{ background: PAYOUT_COLOR }} aria-hidden="true" />
                Auszahlung
                <em className="pct">ohne geldwerten Vorteil</em>
              </th>
              <td>{formatEuro(payoutMonth)}</td>
              <td>{formatEuro(payoutYear, 0)}</td>
            </tr>
          )}
        </tfoot>
      </table>

      <p className="hint" data-testid="employer-costs">
        {employmentHint && <>{employmentHint} </>}
        Arbeitgeberkosten {formatEuro(result.employer.totalCostCents, 0)} {perLabel} (davon Arbeitgeberanteile{' '}
        {formatEuro(result.employer.socialInsuranceCents, 0)}
        {employerExtras.map((e) => (
          <span key={e.field} data-testid={`employer-${e.field}`}>
            , {e.label} {formatEuro(e.value, 0)}
          </span>
        ))}
        , ohne Umlagen).
      </p>

      <NoticeList notices={notices} />
    </>
  );
}
