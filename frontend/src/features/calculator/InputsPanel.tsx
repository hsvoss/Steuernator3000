import { useId, type CSSProperties } from 'react';
import type { YearInfo, YearParameters } from '../../api/types';
import { MoneyInput } from '../../components/MoneyInput';
import { SegmentedControl, type SegmentOption } from '../../components/SegmentedControl';
import { Stepper } from '../../components/Stepper';
import { Switch } from '../../components/Switch';
import { formatDecimal, formatEuro, formatPercent, parseGermanNumber } from '../../lib/format';
import {
  MAX_BIRTH_YEAR,
  MAX_YEAR,
  MIN_BIRTH_YEAR,
  MIN_YEAR,
  changePayPeriod,
  defaultLegalArea,
  hasLegalAreas,
  type CalculatorForm,
  type FormErrors,
  type TaxClass,
} from './formState';
import { FEDERAL_STATES, HEALTH_INSURANCE_LABELS, MONTHS, ROMAN, TAX_CLASS_HINTS } from './labels';

interface InputsPanelProps {
  form: CalculatorForm;
  onChange: (update: (form: CalculatorForm) => CalculatorForm) => void;
  years: YearInfo[] | undefined;
  parameters: YearParameters | undefined;
  errors: FormErrors;
}

const PERIOD_OPTIONS: SegmentOption<CalculatorForm['payPeriod']>[] = [
  { value: 'MONTHLY', label: 'Monat' },
  { value: 'YEARLY', label: 'Jahr' },
];

const TAX_CLASS_OPTIONS: SegmentOption<TaxClass>[] = ([1, 2, 3, 4, 5, 6] as const).map((v) => ({
  value: v,
  label: ROMAN[v],
  ariaLabel: `Steuerklasse ${ROMAN[v]}`,
}));

const LEGAL_AREA_OPTIONS: SegmentOption<NonNullable<CalculatorForm['pensionLegalArea']>>[] = [
  { value: 'WEST', label: 'West', ariaLabel: 'Rechtskreis West' },
  { value: 'EAST', label: 'Ost', ariaLabel: 'Rechtskreis Ost' },
];

const HEALTH_OPTIONS: SegmentOption<CalculatorForm['healthInsuranceType']>[] = (
  ['STATUTORY', 'VOLUNTARY_STATUTORY', 'PRIVATE'] as const
).map((v) => ({ value: v, label: HEALTH_INSURANCE_LABELS[v] }));

const SLIDER_MAX_MONTHLY_CENTS = 1_500_000;
const SLIDER_STEP_MONTHLY_CENTS = 5_000;

const YEAR_STATUS_SUFFIX: Record<YearInfo['status'], string | null> = {
  AVAILABLE: null,
  PARTIAL: 'teilweise',
  UNAVAILABLE: 'kein PAP',
};

function yearOptions(years: YearInfo[] | undefined): { year: number; label: string; title?: string }[] {
  const all = Array.from({ length: MAX_YEAR - MIN_YEAR + 1 }, (_, i) => MIN_YEAR + i);
  return all.map((year) => {
    const info = years?.find((y) => y.year === year);
    const marks = [
      info ? YEAR_STATUS_SUFFIX[info.status] : null,
      info?.parametersProvisional ? 'vorläufig' : null,
    ].filter((m): m is string => m !== null);
    return {
      year,
      label: marks.length > 0 ? `${year} (${marks.join(', ')})` : `${year}`,
      ...(info?.note !== undefined && { title: info.note }),
    };
  });
}

/** Prozent-Eingabe mit Komma, z. B. „2,9“. */
const formatRate = (hundredths: number) => formatDecimal(hundredths / 100, 2);
const parseRate = (text: string) => {
  const n = parseGermanNumber(text);
  return n === null || n < 0 ? null : Math.round(n * 100);
};

export function InputsPanel({ form, onChange, years, parameters, errors }: InputsPanelProps) {
  const uid = useId();
  const ids = {
    gross: `${uid}-gross`,
    grossHint: `${uid}-gross-hint`,
    grossError: `${uid}-gross-error`,
    taxClass: `${uid}-taxclass`,
    taxClassHint: `${uid}-taxclass-hint`,
    year: `${uid}-year`,
    state: `${uid}-state`,
    birthYear: `${uid}-birth-year`,
    birthYearHint: `${uid}-birth-year-hint`,
    legalArea: `${uid}-legal-area`,
    pkvCareError: `${uid}-pkv-care-error`,
    pkvCareHint: `${uid}-pkv-care-hint`,
    health: `${uid}-health`,
    rate: `${uid}-rate`,
    pkv: `${uid}-pkv`,
    pkvCare: `${uid}-pkv-care`,
    month: `${uid}-month`,
    benefit: `${uid}-benefit`,
    allowance: `${uid}-allowance`,
    factor: `${uid}-factor`,
  };
  const set =
    <K extends keyof CalculatorForm>(key: K) =>
    (value: CalculatorForm[K]) =>
      onChange((f) => ({ ...f, [key]: value }));

  const factor = form.payPeriod === 'YEARLY' ? 12 : 1;
  const sliderMax = SLIDER_MAX_MONTHLY_CENTS * factor;
  const sliderValue = Math.min(form.grossCents, sliderMax);
  const perLabel = form.payPeriod === 'YEARLY' ? 'pro Jahr' : 'pro Monat';
  const selectedYear = years?.find((y) => y.year === form.year);
  const statutory = form.healthInsuranceType !== 'PRIVATE';
  const averageRate = parameters?.healthAverageAdditionalRatePercent;
  const provisional = selectedYear?.parametersProvisional === true;
  const showLegalArea = hasLegalAreas(form.year);
  const maxSubsidyHealth = parameters?.maxEmployerSubsidyHealthMonthlyCents;
  const maxSubsidyCare = parameters?.maxEmployerSubsidyCareMonthlyCents;
  const yearDescribedBy =
    [
      selectedYear && selectedYear.status !== 'AVAILABLE' ? `${ids.year}-note` : null,
      provisional ? `${ids.year}-prov` : null,
    ]
      .filter(Boolean)
      .join(' ') || undefined;

  return (
    <>
      <div className="field row2">
        <div>
          <div className="lab">
            <label htmlFor={ids.year}>Abrechnungsjahr</label>
            {provisional && (
              <small
                className="badge"
                id={`${ids.year}-prov`}
                title="Mindestens eine Rechengröße dieses Jahres ist noch nicht amtlich verkündet."
              >
                vorläufig
              </small>
            )}
          </div>
          <select
            id={ids.year}
            value={form.year}
            onChange={(e) => set('year')(Number(e.target.value))}
            aria-describedby={yearDescribedBy}
          >
            {yearOptions(years).map((o) => (
              <option key={o.year} value={o.year} title={o.title}>
                {o.label}
              </option>
            ))}
          </select>
        </div>
        <div>
          <div className="lab" id={`${ids.year}-period`}>
            <span>Zeitraum</span>
          </div>
          <SegmentedControl
            options={PERIOD_OPTIONS}
            value={form.payPeriod}
            labelledBy={`${ids.year}-period`}
            onChange={(p) => onChange((f) => changePayPeriod(f, p))}
          />
        </div>
      </div>
      {selectedYear && selectedYear.status !== 'AVAILABLE' && (
        <p className="hint hint-warn" id={`${ids.year}-note`}>
          {selectedYear.note ??
            (selectedYear.status === 'UNAVAILABLE'
              ? `Für ${selectedYear.year} liegt noch kein amtlicher Programmablaufplan vor.`
              : `Für ${selectedYear.year} liegt nur für einen Teil der Monate ein Programmablaufplan vor.`)}
        </p>
      )}

      <div className="field">
        <label className="lab" htmlFor={ids.gross}>
          <span>Bruttogehalt</span>
          <small id={ids.grossHint}>{perLabel}</small>
        </label>
        <MoneyInput
          id={ids.gross}
          valueCents={form.grossCents}
          onChange={(c) => set('grossCents')(c ?? 0)}
          describedBy={errors.grossCents ? ids.grossError : ids.grossHint}
        />
        <input
          type="range"
          aria-label={`Bruttogehalt ${perLabel}`}
          min={0}
          max={sliderMax}
          step={SLIDER_STEP_MONTHLY_CENTS * factor}
          value={sliderValue}
          aria-valuetext={`${formatDecimal(sliderValue / 100, 0)} Euro`}
          style={{ '--p': `${(sliderValue / sliderMax) * 100}%` } as CSSProperties}
          onChange={(e) => set('grossCents')(Number(e.target.value))}
        />
        {errors.grossCents && (
          <p className="hint hint-error" id={ids.grossError}>
            {errors.grossCents}
          </p>
        )}
      </div>

      <div className="field">
        <div className="lab" id={ids.taxClass}>
          <span>Steuerklasse</span>
        </div>
        <SegmentedControl
          options={TAX_CLASS_OPTIONS}
          value={form.taxClass}
          labelledBy={ids.taxClass}
          onChange={set('taxClass')}
        />
        <p className="hint" id={ids.taxClassHint}>
          {TAX_CLASS_HINTS[form.taxClass]}
        </p>
      </div>

      <div className="field row2">
        <Stepper
          label="Kinderfreibeträge"
          value={form.childAllowanceFactor}
          onChange={set('childAllowanceFactor')}
          min={0}
          max={6}
          step={0.5}
        />
        <Stepper
          label="Kinder unter 25"
          value={form.childrenUnder25}
          onChange={set('childrenUnder25')}
          min={0}
          max={10}
        />
      </div>

      <div className="field row2">
        <div>
          <label className="lab" htmlFor={ids.state}>
            <span>Bundesland</span>
          </label>
          <select
            id={ids.state}
            value={form.federalState}
            onChange={(e) =>
              // Rechtskreis folgt wieder dem Bundesland
              onChange((f) => ({
                ...f,
                federalState: e.target.value as CalculatorForm['federalState'],
                pensionLegalArea: null,
              }))
            }
          >
            {FEDERAL_STATES.map(([code, name]) => (
              <option key={code} value={code}>
                {name}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="lab" htmlFor={ids.birthYear}>
            <span>Geburtsjahr</span>
            {errors.birthYear ? (
              <small className="error-text" id={ids.birthYearHint}>
                {errors.birthYear}
              </small>
            ) : (
              <small id={ids.birthYearHint}>leer = 30 Jahre</small>
            )}
          </label>
          <input
            id={ids.birthYear}
            className="num"
            type="number"
            inputMode="numeric"
            min={MIN_BIRTH_YEAR}
            max={MAX_BIRTH_YEAR}
            placeholder={String(form.year - 30)}
            value={form.birthYear === null || !Number.isFinite(form.birthYear) ? '' : form.birthYear}
            aria-invalid={errors.birthYear ? true : undefined}
            aria-describedby={ids.birthYearHint}
            onChange={(e) => set('birthYear')(e.target.value === '' ? null : Number(e.target.value))}
          />
        </div>
      </div>

      {showLegalArea && (
        <div className="field">
          <div className="lab" id={ids.legalArea}>
            <span>Rechtskreis RV/AV</span>
            <small>bis 2024 getrennte Grenzen West/Ost</small>
          </div>
          <SegmentedControl
            options={LEGAL_AREA_OPTIONS}
            value={form.pensionLegalArea ?? defaultLegalArea(form.federalState)}
            labelledBy={ids.legalArea}
            onChange={set('pensionLegalArea')}
          />
          <p className="hint">
            {form.pensionLegalArea === null
              ? 'Standard aus dem Bundesland; bei Berlin West.'
              : 'Abweichend vom Bundesland gewählt (z. B. Betriebsstätte im anderen Rechtskreis).'}
          </p>
        </div>
      )}

      <Switch label="Kirchensteuer" checked={form.churchMember} onChange={set('churchMember')} />

      <div className="field">
        <div className="lab" id={ids.health}>
          <span>Krankenversicherung</span>
        </div>
        <SegmentedControl
          options={HEALTH_OPTIONS}
          value={form.healthInsuranceType}
          labelledBy={ids.health}
          onChange={set('healthInsuranceType')}
        />
      </div>

      {statutory ? (
        <div className="field">
          <label className="lab" htmlFor={ids.rate}>
            <span>Zusatzbeitrag der Kasse</span>
            {averageRate !== undefined && (
              <small>
                Ø {form.year}: {formatPercent(averageRate)}
              </small>
            )}
          </label>
          <MoneyInput
            id={ids.rate}
            size="small"
            unit="%"
            valueCents={
              form.additionalContributionRatePercent === null
                ? null
                : Math.round(form.additionalContributionRatePercent * 100)
            }
            placeholder={averageRate !== undefined ? formatDecimal(averageRate) : 'Durchschnitt'}
            format={formatRate}
            parse={parseRate}
            onChange={(h) => set('additionalContributionRatePercent')(h === null ? null : h / 100)}
          />
          {errors.additionalContributionRatePercent ? (
            <p className="hint hint-error">{errors.additionalContributionRatePercent}</p>
          ) : (
            <p className="hint">Leer lassen für den durchschnittlichen Zusatzbeitrag.</p>
          )}
        </div>
      ) : (
        <>
          <div className="field">
            <label className="lab" htmlFor={ids.pkv}>
              <span>PKV-Beitrag inkl. Pflege</span>
              <small>pro Monat</small>
            </label>
            <MoneyInput
              id={ids.pkv}
              size="small"
              valueCents={form.privateMonthlyPremiumCents}
              onChange={(c) => set('privateMonthlyPremiumCents')(c ?? 0)}
            />
          </div>
          <div className="field">
            <label className="lab" htmlFor={ids.pkvCare}>
              <span>davon Pflegepflichtversicherung</span>
              <small id={ids.pkvCareHint}>{form.employerSubsidy ? 'Pflicht bei Zuschuss' : 'optional'}</small>
            </label>
            <MoneyInput
              id={ids.pkvCare}
              size="small"
              valueCents={form.privateMonthlyCarePremiumCents}
              onChange={set('privateMonthlyCarePremiumCents')}
              describedBy={errors.privateMonthlyCarePremiumCents ? ids.pkvCareError : ids.pkvCareHint}
              invalid={errors.privateMonthlyCarePremiumCents !== undefined}
            />
            {errors.privateMonthlyCarePremiumCents && (
              <p className="hint hint-error" id={ids.pkvCareError} aria-live="polite">
                {errors.privateMonthlyCarePremiumCents}
              </p>
            )}
          </div>
          <Switch
            label="Arbeitgeberzuschuss"
            checked={form.employerSubsidy}
            onChange={set('employerSubsidy')}
            hint={
              <>
                Zuschuss nach § 257 SGB V / § 61 SGB XI, höchstens die Hälfte des Beitrags
                {maxSubsidyHealth !== undefined && maxSubsidyCare !== undefined
                  ? `, im Monat maximal ${formatEuro(maxSubsidyHealth)} (KV) und ${formatEuro(maxSubsidyCare)} (PV)`
                  : ''}
                . KV und PV werden getrennt begrenzt.
              </>
            }
          />
        </>
      )}

      <details className="more">
        <summary>Weitere Angaben</summary>
        <div className="more-body">
          <div className="field">
            <label className="lab" htmlFor={ids.month}>
              <span>Abrechnungsmonat</span>
              <small>bestimmt den Rechtsstand</small>
            </label>
            <select id={ids.month} value={form.month} onChange={(e) => set('month')(Number(e.target.value))}>
              {MONTHS.map((name, i) => (
                <option key={name} value={i + 1}>
                  {name}
                </option>
              ))}
            </select>
          </div>
          <Switch
            label="Rentenversicherungspflichtig"
            checked={form.pensionInsured}
            onChange={set('pensionInsured')}
          />
          <Switch
            label="Arbeitslosenversicherungspflichtig"
            checked={form.unemploymentInsured}
            onChange={set('unemploymentInsured')}
          />
          <Switch
            label="Elterneigenschaft"
            checked={form.parent}
            onChange={set('parent')}
            hint="Für Eltern ohne Kinder unter 25 bzw. ohne Kinderfreibetrag (kein Kinderlosenzuschlag zur Pflegeversicherung). Mit Kindern wird sie automatisch angenommen."
          />
          <div className="field">
            <label className="lab" htmlFor={ids.benefit}>
              <span>Geldwerter Vorteil</span>
              <small>pro Monat, z. B. Firmenwagen</small>
            </label>
            <MoneyInput
              id={ids.benefit}
              size="small"
              valueCents={form.companyCarBenefitMonthlyCents}
              onChange={(c) => set('companyCarBenefitMonthlyCents')(c ?? 0)}
            />
          </div>
          <div className="field">
            <label className="lab" htmlFor={ids.allowance}>
              <span>Steuerfreibetrag pro Jahr (ELStAM)</span>
            </label>
            <MoneyInput
              id={ids.allowance}
              size="small"
              valueCents={form.annualTaxAllowanceCents}
              onChange={(c) => set('annualTaxAllowanceCents')(c ?? 0)}
            />
          </div>
          {form.taxClass === 4 && (
            <div className="field">
              <label className="lab" htmlFor={ids.factor}>
                <span>Faktor (Faktorverfahren)</span>
                <small>optional, z. B. 0,912</small>
              </label>
              <MoneyInput
                id={ids.factor}
                size="small"
                unit=""
                valueCents={form.factor === null ? null : Math.round(form.factor * 1000)}
                format={(v) => formatDecimal(v / 1000, 3)}
                parse={(t) => {
                  const n = parseGermanNumber(t);
                  return n === null ? null : Math.round(n * 1000);
                }}
                onChange={(v) => set('factor')(v === null ? null : v / 1000)}
              />
              {errors.factor && <p className="hint hint-error">{errors.factor}</p>}
            </div>
          )}
        </div>
      </details>
    </>
  );
}
