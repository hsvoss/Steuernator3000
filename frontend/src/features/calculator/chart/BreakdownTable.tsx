import type { ReactNode } from 'react';
import type { NetSalaryResult } from '../../../api/types';
import { formatEuro, formatShare } from '../../../lib/format';
import {
  BENEFIT_COLOR,
  DEDUCTIONS,
  PAYOUT_COLOR,
  benefitCents,
  deductionAmounts,
  type DeductionGroup,
} from '../deductions';

interface BreakdownTableProps {
  result: NetSalaryResult;
}

const GROUP_TOTAL: Record<DeductionGroup, string> = {
  social: 'Sozialversicherung gesamt',
  tax: 'Steuern gesamt',
};

/**
 * Tabelle zum gewählten Gehalt: Betrag, Anteil am Brutto und kumulierter Anteil der Abzüge
 * in Stapelreihenfolge der Grafik. Summen stammen aus der API (`totalCents`).
 */
export function BreakdownTable({ result }: BreakdownTableProps) {
  const gross = result.taxableGrossCents ?? result.grossCents;
  const amounts = deductionAmounts(result);
  const groupTotals: Record<DeductionGroup, number> = {
    social: result.socialInsurance.totalCents,
    tax: result.taxes.totalCents,
  };
  const period = result.payPeriod === 'YEARLY' ? 'pro Jahr' : 'pro Monat';

  let cumulative = 0;
  const rows: ReactNode[] = [];
  (['social', 'tax'] as const).forEach((group) => {
    DEDUCTIONS.filter((d) => d.group === group).forEach((d) => {
      const value = amounts[d.key];
      if (value === 0) return;
      cumulative += value;
      rows.push(
        <tr key={d.key}>
          <th scope="row">
            <i className="dot" style={{ background: d.color }} aria-hidden="true" />
            {d.label}
          </th>
          <td>{formatEuro(value)}</td>
          <td>{formatShare(value, gross)}</td>
          <td>{formatShare(cumulative, gross)}</td>
        </tr>,
      );
    });
    rows.push(
      <tr key={`sum-${group}`} className="sub">
        <th scope="row">{GROUP_TOTAL[group]}</th>
        <td>{formatEuro(groupTotals[group])}</td>
        <td>{formatShare(groupTotals[group], gross)}</td>
        <td>{formatShare(cumulative, gross)}</td>
      </tr>,
    );
  });
  const totalDeductions = groupTotals.social + groupTotals.tax;
  const benefit = benefitCents(result);

  return (
    <table className="stackleg">
      <caption className="visually-hidden">Abzüge beim gewählten Gehalt</caption>
      <thead>
        <tr>
          <th scope="col">
            Bei {formatEuro(gross, 0)} {period}
          </th>
          <th scope="col">Betrag</th>
          <th scope="col">Anteil</th>
          <th scope="col">kumuliert</th>
        </tr>
      </thead>
      <tbody>{rows}</tbody>
      <tfoot>
        <tr className="t">
          <th scope="row">Abzüge gesamt</th>
          <td>{formatEuro(totalDeductions)}</td>
          <td />
          <td>{formatShare(totalDeductions, gross)}</td>
        </tr>
        <tr className="t">
          <th scope="row">
            {benefit === 0 && <i className="dot" style={{ background: PAYOUT_COLOR }} aria-hidden="true" />}
            Netto
          </th>
          <td>{formatEuro(result.netCents)}</td>
          <td>{formatShare(result.netCents, gross)}</td>
          <td />
        </tr>
        {benefit > 0 && (
          <>
            <tr>
              <th scope="row">
                <i className="dot" style={{ background: BENEFIT_COLOR }} aria-hidden="true" />
                Geldwerter Vorteil (nicht ausgezahlt)
              </th>
              <td>{formatEuro(benefit)}</td>
              <td>{formatShare(benefit, gross)}</td>
              <td />
            </tr>
            <tr className="t">
              <th scope="row">
                <i className="dot" style={{ background: PAYOUT_COLOR }} aria-hidden="true" />
                Auszahlung
              </th>
              <td>{formatEuro(result.payoutCents)}</td>
              <td>{formatShare(result.payoutCents, gross)}</td>
              <td />
            </tr>
          </>
        )}
      </tfoot>
    </table>
  );
}
