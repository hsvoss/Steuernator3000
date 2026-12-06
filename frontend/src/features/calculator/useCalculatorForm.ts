import { useCallback, useEffect, useState } from 'react';
import { DEFAULT_FORM, restoreForm, type CalculatorForm } from './formState';

const STORAGE_KEY = 'steuernator3000.form.v1';

function load(): CalculatorForm {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    return raw ? restoreForm(JSON.parse(raw)) : DEFAULT_FORM;
  } catch {
    return DEFAULT_FORM;
  }
}

/**
 * Formularzustand; wird (falls möglich) im `localStorage` dieses Browsers gemerkt.
 * @param initial Startwert (Tests); ohne Angabe wird der gespeicherte Zustand geladen.
 */
export function useCalculatorForm(initial?: CalculatorForm, persist = true) {
  const [form, setForm] = useState<CalculatorForm>(() => initial ?? (persist ? load() : DEFAULT_FORM));

  useEffect(() => {
    if (!persist) return;
    const id = setTimeout(() => {
      try {
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(form));
      } catch {
        /* Speicher nicht verfügbar – egal */
      }
    }, 400);
    return () => clearTimeout(id);
  }, [form, persist]);

  const update = useCallback((fn: (f: CalculatorForm) => CalculatorForm) => setForm(fn), []);
  return [form, update] as const;
}
