import { formatEuro } from '../../lib/format';

interface NetDockProps {
  visible: boolean;
  netCents: number | undefined;
  perLabel: string;
}

/** Schwebende, durchscheinende Netto-Leiste auf schmalen Bildschirmen, sobald das Ergebnis aus dem Bild scrollt. */
export function NetDock({ visible, netCents, perLabel }: NetDockProps) {
  return (
    <div className={visible ? 'dock on' : 'dock'} aria-hidden="true">
      <span>Netto {perLabel}</span>
      <b>{netCents === undefined ? '–' : formatEuro(netCents, 0)}</b>
    </div>
  );
}
