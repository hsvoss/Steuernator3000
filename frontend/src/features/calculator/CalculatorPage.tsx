import { useCallback, useEffect, useMemo, useState } from 'react';
import { describeError } from '../../api/errors';
import { useNetSalary, useNetSalaryCurve, useYearParameters, useYears } from '../../api/queries';
import { useDebouncedValue } from '../../lib/useDebouncedValue';
import { BreakdownTable } from './chart/BreakdownTable';
import { NetCurveChart } from './chart/NetCurveChart';
import {
  defaultLegalArea,
  hasLegalAreas,
  toCurveRequest,
  toNetSalaryRequest,
  validateForm,
  withYearlyGross,
  yearlyGrossCents,
  type CalculatorForm,
} from './formState';
import { InputsPanel } from './InputsPanel';
import { NetDock } from './NetDock';
import { ResultPanel } from './ResultPanel';
import { useCalculatorForm } from './useCalculatorForm';

/** Entprellzeit für die Einzelberechnung (Tippen, Slider, Scrubben). */
export const CALCULATION_DEBOUNCE_MS = 150;
/** Die Kurve ist teurer und ändert sich seltener. */
export const CURVE_DEBOUNCE_MS = 300;

interface CalculatorPageProps {
  initialForm?: CalculatorForm;
  /** Formular im localStorage merken (in Tests aus). */
  persist?: boolean;
}

export function CalculatorPage({ initialForm, persist = true }: CalculatorPageProps) {
  const [form, setForm] = useCalculatorForm(initialForm, persist);
  const errors = useMemo(() => validateForm(form), [form]);

  // Datenfluss: Formular → Request (rein) → Entprellen → TanStack Query → API
  const request = useMemo(() => toNetSalaryRequest(form), [form]);
  const curveRequest = useMemo(() => toCurveRequest(form), [form]);
  const debouncedRequest = useDebouncedValue(request, CALCULATION_DEBOUNCE_MS);
  const debouncedCurveRequest = useDebouncedValue(curveRequest, CURVE_DEBOUNCE_MS);

  const years = useYears();
  const parameters = useYearParameters(form.year, form.month);
  const calculation = useNetSalary(debouncedRequest);
  const curve = useNetSalaryCurve(debouncedCurveRequest);

  const result = calculation.isError ? undefined : calculation.data;
  const calcError = calculation.isError ? describeError(calculation.error, debouncedRequest?.year) : null;
  const curveError = curve.isError
    ? describeError(curve.error, debouncedCurveRequest?.baseRequest.year)
    : null;
  const perLabel = form.payPeriod === 'YEARLY' ? 'pro Jahr' : 'pro Monat';
  const toMonthly = (cents: number) => (result?.payPeriod === 'YEARLY' ? Math.round(cents / 12) : cents);
  const selectedMonthly =
    result === undefined
      ? undefined
      : { netCents: toMonthly(result.netCents), payoutCents: toMonthly(result.payoutCents) };

  const onScrub = useCallback((yearly: number) => setForm((f) => withYearlyGross(f, yearly)), [setForm]);

  // Netto-Leiste einblenden, wenn die große Zahl aus dem Bild scrollt
  const [netEl, setNetEl] = useState<HTMLDivElement | null>(null);
  const [netOffscreen, setNetOffscreen] = useState(false);
  useEffect(() => {
    if (!netEl || typeof IntersectionObserver === 'undefined') return;
    const io = new IntersectionObserver(([entry]) => setNetOffscreen(entry ? !entry.isIntersecting : false));
    io.observe(netEl);
    return () => io.disconnect();
  }, [netEl]);

  return (
    <>
      <div className="band">
        <div className="wrap">
          <h1>Brutto-Netto-Rechner</h1>
          <p className="lede">
            Lohnsteuer und Sozialabgaben für Angestellte in Deutschland, Abrechnungsjahr {form.year}.
          </p>

          <div className="grid">
            <section
              className={calculation.isFetching ? 'card result is-fetching' : 'card result'}
              aria-label="Ergebnis"
              aria-busy={calculation.isFetching}
            >
              <ResultPanel
                result={result}
                error={calcError}
                pending={calculation.isPending || calculation.isFetching}
                netRef={setNetEl}
              />
            </section>

            <form
              className="card inputs"
              aria-label="Eingaben"
              onSubmit={(e) => e.preventDefault()}
              noValidate
            >
              <InputsPanel
                form={form}
                onChange={setForm}
                years={years.data}
                parameters={parameters.data}
                errors={errors}
              />
            </form>
          </div>
        </div>
      </div>

      <div className="band band-tight">
        <div className="wrap">
          <section className="card chartcard" aria-labelledby="chart-title">
            <h2 id="chart-title">Wie viel vom Brutto bleibt</h2>
            <p>
              Monatliche Auszahlung (blau) und Abzüge, gestapelt über dem Jahresbrutto; ein geldwerter Vorteil
              erscheint grau darüber. Ab den gestrichelten Beitragsbemessungsgrenzen wachsen die Sozialabgaben
              nicht mehr mit. Ziehe über die Grafik, um ein Gehalt zu wählen.
            </p>
            <NetCurveChart
              curve={curve.isError ? undefined : curve.data}
              parameters={parameters.data}
              legalArea={
                hasLegalAreas(form.year)
                  ? (form.pensionLegalArea ?? defaultLegalArea(form.federalState))
                  : 'WEST'
              }
              selectedYearlyGrossCents={yearlyGrossCents(form)}
              selectedMonthly={selectedMonthly}
              onScrub={onScrub}
              status={curve.isError ? 'error' : curve.isFetching || curve.isPending ? 'loading' : 'ready'}
              {...(curveError && { errorMessage: curveError.title })}
            />
            {result && <BreakdownTable result={result} />}
          </section>
          <p className="foot">
            Alle Beträge berechnet der Steuernator3000-Server: Lohnsteuer, Solidaritätszuschlag und
            Kirchensteuer-Bemessungsgrundlage centgenau nach dem amtlichen Programmablaufplan des BMF
            {result ? ` (${result.papVersion})` : ''}, Sozialabgaben nach SGB IV/V/VI/XI/III. Jahreswerte in
            der Ergebnistabelle sind das Zwölffache des Monats (bzw. umgekehrt). Die Faustformel ist nur eine
            Orientierung. Keine Steuerberatung.
          </p>
        </div>
      </div>

      <NetDock visible={netOffscreen} netCents={result?.netCents} perLabel={perLabel} />
    </>
  );
}
