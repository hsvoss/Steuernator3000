/**
 * Anzeigeformatierung. Geldbeträge kommen immer als ganzzahlige Cent – umgerechnet wird erst hier.
 */

const euroFormatters = new Map<number, Intl.NumberFormat>();

function euroFormatter(fractionDigits: number): Intl.NumberFormat {
  let f = euroFormatters.get(fractionDigits);
  if (!f) {
    f = new Intl.NumberFormat('de-DE', {
      style: 'currency',
      currency: 'EUR',
      minimumFractionDigits: fractionDigits,
      maximumFractionDigits: fractionDigits,
    });
    euroFormatters.set(fractionDigits, f);
  }
  return f;
}

/** `123456` → `"1.234,56 €"` (bzw. `"1.235 €"` mit `fractionDigits = 0`). */
export function formatEuro(cents: number, fractionDigits: 0 | 2 = 2): string {
  return euroFormatter(fractionDigits).format(cents / 100);
}

/** Wie `formatEuro`, aber Abzüge mit typografischem Minus: `"−393,75 €"`. */
export function formatDeduction(cents: number, fractionDigits: 0 | 2 = 2): string {
  return cents === 0 ? formatEuro(0, fractionDigits) : `−${formatEuro(Math.abs(cents), fractionDigits)}`;
}

const integerFormatter = new Intl.NumberFormat('de-DE', { maximumFractionDigits: 0 });

/** Ganze Euro ohne Währungszeichen für Eingabefelder: `450000` → `"4.500"`. */
export function formatEuroInput(cents: number): string {
  return integerFormatter.format(Math.round(cents / 100));
}

/** Zahl mit Komma: `1.5` → `"1,5"`. */
export function formatDecimal(value: number, maxFractionDigits = 2): string {
  return new Intl.NumberFormat('de-DE', { maximumFractionDigits: maxFractionDigits }).format(value);
}

/** Anteil in Prozent mit einer Nachkommastelle: `(65775, 450000)` → `"14,6 %"`. */
export function formatShare(partCents: number, wholeCents: number): string {
  if (wholeCents <= 0) return '–';
  return `${new Intl.NumberFormat('de-DE', { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(
    (partCents / wholeCents) * 100,
  )}\u00a0%`;
}

/** Prozentsatz aus der API (z. B. `2.9`) → `"2,9 %"`. */
export function formatPercent(value: number, maxFractionDigits = 2): string {
  return `${formatDecimal(value, maxFractionDigits)}\u00a0%`;
}

/** Kompakte Achsbeschriftung: `6000000` Cent → `"60k"`. */
export function formatThousands(cents: number): string {
  return `${integerFormatter.format(cents / 100_000)}k`;
}

/**
 * Liest deutsch (`4.500,50`) oder technisch (`4500.5`) geschriebene Zahlen.
 * Gibt `null` zurück, wenn keine Zahl erkennbar ist.
 */
export function parseGermanNumber(input: string): number | null {
  const s = normalizeNumber(input);
  if (s === null) return null;
  const n = Number(s);
  return Number.isFinite(n) ? n : null;
}

/**
 * Liest eine Euro-Eingabe und liefert ganzzahlige Cent – ohne Gleitkomma-Umweg
 * (Rundung ab der dritten Nachkommastelle kaufmännisch). Negative Werte → `null`.
 */
export function parseEuroToCents(input: string): number | null {
  const s = normalizeNumber(input);
  if (s === null || s.startsWith('-')) return null;
  const [intPart = '', fracPart = ''] = s.split('.');
  const cents = Number(intPart || '0') * 100 + Number((fracPart + '00').slice(0, 2));
  const roundUp = Number(fracPart.charAt(2) || '0') >= 5 ? 1 : 0;
  const result = cents + roundUp;
  return Number.isSafeInteger(result) ? result : null;
}

/** Bringt `4.500,50` / `4500.5` / `4.500` in die Form `4500.50` bzw. `4500`. */
function normalizeNumber(input: string): string | null {
  let s = input.trim().replace(/[\s\u00a0€%]/g, '');
  if (s === '') return null;
  if (s.includes(',')) {
    s = s.replace(/\./g, '').replace(',', '.');
  } else if (/^\d{1,3}(\.\d{3})+$/.test(s)) {
    s = s.replace(/\./g, '');
  }
  return /^-?(\d+\.?\d*|\.\d+)$/.test(s) ? s : null;
}
