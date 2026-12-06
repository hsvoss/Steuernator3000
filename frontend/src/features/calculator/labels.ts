import type { FederalState, HealthInsuranceType } from '../../api/types';
import type { TaxClass } from './formState';

/** Anzeigenamen der Bundesländer (Reihenfolge der Auswahlliste). */
export const FEDERAL_STATES: readonly (readonly [FederalState, string])[] = [
  ['BW', 'Baden-Württemberg'],
  ['BY', 'Bayern'],
  ['BE', 'Berlin'],
  ['BB', 'Brandenburg'],
  ['HB', 'Bremen'],
  ['HH', 'Hamburg'],
  ['HE', 'Hessen'],
  ['MV', 'Mecklenburg-Vorpommern'],
  ['NI', 'Niedersachsen'],
  ['NW', 'Nordrhein-Westfalen'],
  ['RP', 'Rheinland-Pfalz'],
  ['SL', 'Saarland'],
  ['SN', 'Sachsen'],
  ['ST', 'Sachsen-Anhalt'],
  ['SH', 'Schleswig-Holstein'],
  ['TH', 'Thüringen'],
];

export const TAX_CLASS_HINTS: Record<TaxClass, string> = {
  1: 'Ledig, geschieden oder verwitwet.',
  2: 'Alleinerziehend, mit Entlastungsbetrag.',
  3: 'Verheiratet, Partner in Klasse V oder ohne Einkommen.',
  4: 'Verheiratet, beide verdienen ähnlich.',
  5: 'Verheiratet, Partner in Klasse III.',
  6: 'Zweit- oder Nebenjob.',
};

export const ROMAN: Record<TaxClass, string> = { 1: 'I', 2: 'II', 3: 'III', 4: 'IV', 5: 'V', 6: 'VI' };

export const HEALTH_INSURANCE_LABELS: Record<HealthInsuranceType, string> = {
  STATUTORY: 'Gesetzlich',
  VOLUNTARY_STATUTORY: 'Freiwillig',
  PRIVATE: 'Privat',
};

export const MONTHS = [
  'Januar',
  'Februar',
  'März',
  'April',
  'Mai',
  'Juni',
  'Juli',
  'August',
  'September',
  'Oktober',
  'November',
  'Dezember',
] as const;
