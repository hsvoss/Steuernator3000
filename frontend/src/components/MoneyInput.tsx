import { useState, type ReactNode } from 'react';
import { formatEuroInput, parseEuroToCents } from '../lib/format';

interface MoneyInputProps {
  id: string;
  /** Betrag in Cent; `null` = leer. */
  valueCents: number | null;
  onChange: (cents: number | null) => void;
  unit?: ReactNode;
  size?: 'large' | 'small';
  placeholder?: string;
  describedBy?: string;
  /** Markiert das Feld als fehlerhaft (`aria-invalid`). */
  invalid?: boolean;
  /** Formatierung beim Verlassen des Feldes (Standard: ganze Euro mit Tausenderpunkt). */
  format?: (cents: number) => string;
  parse?: (text: string) => number | null;
}

/**
 * Textfeld für Geldbeträge mit deutscher Schreibweise.
 * Während der Eingabe bleibt der getippte Text stehen; außerhalb des Fokus wird formatiert.
 */
export function MoneyInput({
  id,
  valueCents,
  onChange,
  unit = '€',
  size = 'large',
  placeholder,
  describedBy,
  invalid = false,
  format = formatEuroInput,
  parse = parseEuroToCents,
}: MoneyInputProps) {
  const [draft, setDraft] = useState<string | null>(null);
  const shown = draft ?? (valueCents === null ? '' : format(valueCents));
  return (
    <div className={size === 'small' ? 'money money-sm' : 'money'}>
      <input
        id={id}
        inputMode="decimal"
        autoComplete="off"
        value={shown}
        placeholder={placeholder}
        aria-describedby={describedBy}
        aria-invalid={invalid || undefined}
        onFocus={() => setDraft(shown)}
        onChange={(e) => {
          setDraft(e.target.value);
          const cents = parse(e.target.value);
          if (e.target.value.trim() === '') onChange(null);
          else if (cents !== null) onChange(cents);
        }}
        onBlur={() => setDraft(null)}
      />
      <span aria-hidden="true">{unit}</span>
    </div>
  );
}
