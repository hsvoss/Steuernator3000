import { describe, expect, it } from 'vitest';
import {
  formatDeduction,
  formatEuro,
  formatEuroInput,
  formatPercent,
  formatShare,
  formatThousands,
  parseEuroToCents,
  parseGermanNumber,
} from './format';

const NBSP = '\u00a0';

describe('formatEuro', () => {
  it('formatiert Cent als Euro mit deutschem Tausender- und Dezimaltrennzeichen', () => {
    expect(formatEuro(123_456)).toBe(`1.234,56${NBSP}€`);
    expect(formatEuro(0)).toBe(`0,00${NBSP}€`);
    expect(formatEuro(5)).toBe(`0,05${NBSP}€`);
  });

  it('rundet bei ganzen Euro kaufmännisch', () => {
    expect(formatEuro(295_775, 0)).toBe(`2.958${NBSP}€`);
    expect(formatEuro(10_000_000_000, 0)).toBe(`100.000.000${NBSP}€`);
  });

  it('stellt Abzüge mit typografischem Minus dar', () => {
    expect(formatDeduction(56_350)).toBe(`−563,50${NBSP}€`);
    expect(formatDeduction(0)).toBe(`0,00${NBSP}€`);
  });
});

describe('weitere Formatierungen', () => {
  it('Eingabefeld: ganze Euro mit Tausenderpunkt', () => {
    expect(formatEuroInput(450_000)).toBe('4.500');
    expect(formatEuroInput(5_400_000)).toBe('54.000');
  });

  it('Anteile und Prozentsätze', () => {
    expect(formatShare(65_775, 450_000)).toBe(`14,6${NBSP}%`);
    expect(formatShare(1, 0)).toBe('–');
    expect(formatPercent(2.9)).toBe(`2,9${NBSP}%`);
    expect(formatThousands(6_000_000)).toBe('60k');
  });
});

describe('parseGermanNumber / parseEuroToCents', () => {
  it.each([
    ['4.500', 4500],
    ['4.500,50', 4500.5],
    ['4500.5', 4500.5],
    ['2,9', 2.9],
    [' 1 234 € ', 1234],
    ['', null],
    ['abc', null],
  ])('parseGermanNumber(%j) = %j', (input, expected) => {
    expect(parseGermanNumber(input)).toBe(expected);
  });

  it.each([
    ['4.500', 450_000],
    ['4.500,5', 450_050],
    ['0,07', 7],
    ['0,005', 1],
    ['0,004', 0],
    ['1.234.567,89', 123_456_789],
    ['-5', null],
    ['x', null],
  ])('parseEuroToCents(%j) = %j (ganzzahlig, ohne Gleitkomma)', (input, expected) => {
    expect(parseEuroToCents(input)).toBe(expected);
  });
});
