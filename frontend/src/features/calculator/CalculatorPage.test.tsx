import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { papNotAvailableProblem } from '../../../test/msw/fixtures';
import { received } from '../../../test/msw/handlers';
import { server } from '../../../test/msw/server';
import { renderWithClient } from '../../../test/render';
import { CalculatorPage } from './CalculatorPage';
import { DEFAULT_FORM, type CalculatorForm } from './formState';

const NBSP = ' ';

function renderPage(patch: Partial<CalculatorForm> = {}) {
  return renderWithClient(<CalculatorPage initialForm={{ ...DEFAULT_FORM, ...patch }} persist={false} />);
}

const chartEl = async () =>
  (await screen.findByRole('img', { name: /Aufteilung des Bruttogehalts/ })) as unknown as HTMLElement;

// jsdom hat kein Layout: der Grafik eine Größe geben, damit das SVG gezeichnet wird.
beforeEach(() => {
  Object.defineProperty(HTMLElement.prototype, 'clientWidth', { configurable: true, get: () => 800 });
  Object.defineProperty(HTMLElement.prototype, 'clientHeight', { configurable: true, get: () => 400 });
});
afterEach(() => {
  const proto = HTMLElement.prototype as unknown as { clientWidth?: number; clientHeight?: number };
  delete proto.clientWidth;
  delete proto.clientHeight;
});

describe('CalculatorPage', () => {
  it('zeigt das Ergebnis der API: Netto, Abzüge, Arbeitgeberkosten', async () => {
    renderPage();
    const net = await screen.findByTestId('net-amount');
    expect(net).toHaveTextContent(`2.958${NBSP}€`);

    const result = screen.getByRole('region', { name: 'Ergebnis' });
    expect(within(result).getByText('Lohnsteuer')).toBeInTheDocument();
    expect(within(result).getByText(`−563,50${NBSP}€`)).toBeInTheDocument();
    expect(within(result).getByText(`−418,50${NBSP}€`)).toBeInTheDocument();
    expect(within(result).getByText('Lohnsteuer2026')).toBeInTheDocument();
    expect(screen.getByTestId('employer-costs')).toHaveTextContent(
      `Arbeitgeberkosten 5.452${NBSP}€ pro Monat`,
    );

    // Tabelle unter der Grafik mit Zwischensummen
    const table = await screen.findByRole('table', { name: 'Abzüge beim gewählten Gehalt' });
    expect(within(table).getByText('Sozialversicherung gesamt')).toBeInTheDocument();
    expect(within(table).getByText('Steuern gesamt')).toBeInTheDocument();
    expect(within(table).getByText(`978,75${NBSP}€`)).toBeInTheDocument();
    // Netto-Quote 2.957,75 / 4.500 = 65,7 %
    expect(within(table).getAllByText(`65,7${NBSP}%`).length).toBeGreaterThan(0);
  });

  it('bildet Formulareingaben auf den Request ab (entprellt) und lädt die Kurve getrennt', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByTestId('net-amount');
    await waitFor(() => expect(received.curve).toHaveLength(1));

    await user.click(screen.getByRole('radio', { name: 'Steuerklasse III' }));
    await user.click(screen.getByRole('switch', { name: 'Kirchensteuer' }));
    await user.click(screen.getByRole('button', { name: 'Kinderfreibeträge erhöhen' }));

    await waitFor(() =>
      expect(received.netSalary.at(-1)).toMatchObject({
        taxClass: 3,
        churchMember: true,
        childAllowanceFactor: 0.5,
        parent: true,
        grossCents: 450_000,
        payPeriod: 'MONTHLY',
      }),
    );

    // Brutto über den Slider ändern: neue Einzelberechnung, aber keine neue Kurve
    await waitFor(() => expect(received.curve.at(-1)?.baseRequest.taxClass).toBe(3));
    const curveRequests = received.curve.length;
    fireEvent.change(screen.getByRole('slider', { name: /Bruttogehalt/ }), { target: { value: '600000' } });
    await waitFor(() => expect(received.netSalary.at(-1)?.grossCents).toBe(600_000));
    await new Promise((r) => setTimeout(r, 400));
    expect(received.curve.length).toBe(curveRequests);
  });

  it('zeigt PAP_NOT_AVAILABLE verständlich an', async () => {
    server.use(
      http.post('*/api/v1/calculations/net-salary', async ({ request }) => {
        const body = (await request.json()) as { year: number };
        if (body.year === 2024) {
          return HttpResponse.json(papNotAvailableProblem(2024), {
            status: 422,
            headers: { 'Content-Type': 'application/problem+json' },
          });
        }
        return HttpResponse.json({ message: 'unerwartet' }, { status: 500 });
      }),
    );
    const user = userEvent.setup();
    renderPage();

    await user.selectOptions(screen.getByLabelText('Abrechnungsjahr'), '2024');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Für 2024 liegt der amtliche Programmablaufplan nicht vor.');
    expect(alert).toHaveTextContent('Für den Zeitraum 12/2024 ist kein Programmablaufplan hinterlegt.');
    expect(screen.queryByTestId('net-amount')).not.toBeInTheDocument();
  });

  it('markiert nicht verfügbare Jahre in der Auswahl', async () => {
    renderPage();
    const select = screen.getByLabelText('Abrechnungsjahr');
    expect(
      await within(select).findByRole('option', { name: '2027 (kein PAP, vorläufig)' }),
    ).toBeInTheDocument();
    expect(within(select).getByRole('option', { name: '2026' })).toBeInTheDocument();
    expect(within(select).getAllByRole('option')).toHaveLength(8);
  });

  it('zeichnet die Grafik mit BBG-Linien, Faustformel und Markierung', async () => {
    renderPage();
    const chart = await screen.findByRole('img', { name: /Aufteilung des Bruttogehalts/ });
    await waitFor(() =>
      expect(within(chart as unknown as HTMLElement).getAllByTestId('bbg-line')).toHaveLength(2),
    );
    expect(chart.querySelector('[data-testid="rule-of-thumb"]')).not.toBeNull();
    expect(chart.querySelectorAll('path[data-layer]').length).toBeGreaterThanOrEqual(6);
    expect(chart.querySelector('path[data-layer="churchTax"]')).toBeNull();
    // ohne geldwerten Vorteil keine graue Fläche, ohne PKV keine PKV-Fläche
    expect(chart.querySelector('path[data-layer="payout"]')).not.toBeNull();
    expect(chart.querySelector('path[data-layer="benefit"]')).toBeNull();
    expect(chart.querySelector('path[data-layer="privatePremium"]')).toBeNull();
    const legend = screen.getByRole('list', { name: 'Legende' });
    expect(within(legend).getByText('Auszahlung')).toBeInTheDocument();
    expect(within(legend).queryByText(/Geldwerter Vorteil/)).toBeNull();
    // Tooltip der BBG mit Höchstzuschuss aus den Rechengrößen
    expect(within(chart).getAllByTestId('bbg-line')[0]?.querySelector('title')?.textContent).toMatch(
      /Höchstzuschuss des Arbeitgebers zur PKV: KV 540,53\u00a0€, PV 104,63\u00a0€/,
    );
    expect(screen.getByText('Faustformel (0,53 × Brutto + 502 €)')).toBeInTheDocument();
    expect(within(chart as unknown as HTMLElement).getByText(`BBG KV/PV 69.750${NBSP}€`)).toBeInTheDocument();
  });

  it('bedient die Steuerklasse per Tastatur', async () => {
    const user = userEvent.setup();
    renderPage();
    const one = screen.getByRole('radio', { name: 'Steuerklasse I' });
    one.focus();
    await user.keyboard('{ArrowRight}{ArrowRight}');
    expect(screen.getByRole('radio', { name: 'Steuerklasse III' })).toHaveAttribute('aria-checked', 'true');
    expect(screen.getByRole('radio', { name: 'Steuerklasse III' })).toHaveFocus();
    await user.keyboard('{End}');
    expect(screen.getByRole('radio', { name: 'Steuerklasse VI' })).toHaveAttribute('aria-checked', 'true');
  });

  it('zeigt Hinweise der Berechnung mit verständlicher Überschrift, unbekannte Codes mit der Servermeldung', async () => {
    server.use(
      http.post('*/api/v1/calculations/net-salary', async () => {
        const { netSalary2026Fixture } = await import('../../../test/msw/fixtures');
        return HttpResponse.json({
          ...netSalary2026Fixture,
          notices: [
            { code: 'PARENT_IMPLIED', message: 'Elterneigenschaft wegen Kinderangaben angenommen.' },
            { code: 'PROVISIONAL_PARAMETERS', message: '' },
            { code: 'NEU_UNBEKANNT', message: 'Ein ganz neuer Hinweis.' },
          ],
        });
      }),
    );
    renderPage();
    const list = await screen.findByRole('list', { name: 'Hinweise zur Berechnung' });
    const items = within(list).getAllByRole('listitem');
    expect(items).toHaveLength(3);
    expect(items[0]).toHaveAttribute('data-code', 'PARENT_IMPLIED');
    expect(items[0]).toHaveTextContent(
      'Elterneigenschaft angenommen: Elterneigenschaft wegen Kinderangaben angenommen.',
    );
    // leere Servermeldung → eigener Ersatztext
    expect(items[1]).toHaveTextContent('Vorläufige Rechengrößen: Einige Rechengrößen dieses Jahres');
    expect(items[2]).toHaveTextContent('Hinweis: Ein ganz neuer Hinweis.');
    expect(items[0]?.querySelector('svg.notice-icon')).not.toBeNull();
  });

  it('zeigt keine Hinweisliste ohne notices', async () => {
    renderPage();
    await screen.findByTestId('net-amount');
    expect(screen.queryByRole('list', { name: 'Hinweise zur Berechnung' })).toBeNull();
  });

  it('stapelt bei geldwertem Vorteil die Auszahlung unten und den Vorteil grau darüber', async () => {
    renderPage({ companyCarBenefitMonthlyCents: 50_000 });
    const chart = await chartEl();
    await waitFor(() => expect(chart.querySelector('path[data-layer="benefit"]')).not.toBeNull());
    const layers = [...chart.querySelectorAll('path[data-layer]')].map((p) => p.getAttribute('data-layer'));
    expect(layers.slice(0, 3)).toEqual(['payout', 'benefit', 'pension']);
    expect(chart.querySelector('path[data-layer="payout"]')).toHaveAttribute('fill', 'var(--blue)');
    expect(chart.querySelector('path[data-layer="benefit"]')).toHaveAttribute('fill', 'var(--benefit)');
    const legend = screen.getByRole('list', { name: 'Legende' });
    expect(within(legend).getByText('Geldwerter Vorteil (nicht ausgezahlt)')).toBeInTheDocument();

    // Markierung beschriftet die Auszahlung; Ergebnis nennt Netto und Auszahlung
    await waitFor(() =>
      expect(within(chart).getByText(`Auszahlung 2.458${NBSP}€/Monat`)).toBeInTheDocument(),
    );
    const table = screen.getByRole('table', { name: 'Abzüge beim gewählten Gehalt' });
    expect(within(table).getByText('Auszahlung')).toBeInTheDocument();
    expect(within(table).getByText(`500,00${NBSP}€`)).toBeInTheDocument();
    expect(received.netSalary.at(-1)).toMatchObject({ companyCarBenefitMonthlyCents: 50_000 });
  });

  it('PKV: verlangt den PV-Anteil bei Arbeitgeberzuschuss, sendet bis dahin nichts', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByTestId('net-amount');
    const before = received.netSalary.length;

    await user.click(screen.getByRole('radio', { name: 'Privat' }));
    const care = screen.getByLabelText(/davon Pflegepflichtversicherung/);
    expect(care).toHaveAttribute('aria-invalid', 'true');
    expect(
      screen.getByText(
        'Bitte den Anteil der Pflegepflichtversicherung angeben – nötig für den Arbeitgeberzuschuss.',
      ),
    ).toBeInTheDocument();
    await new Promise((r) => setTimeout(r, 300));
    expect(received.netSalary.length).toBe(before);

    // Ohne Zuschuss ist das Feld optional
    await user.click(screen.getByRole('switch', { name: 'Arbeitgeberzuschuss' }));
    expect(care).not.toHaveAttribute('aria-invalid');
    await user.click(screen.getByRole('switch', { name: 'Arbeitgeberzuschuss' }));

    await user.type(care, '110');
    expect(care).not.toHaveAttribute('aria-invalid');
    await waitFor(() =>
      expect(received.netSalary.at(-1)?.healthInsurance).toEqual({
        type: 'PRIVATE',
        privateMonthlyPremiumCents: 65_000,
        privateMonthlyCarePremiumCents: 11_000,
        employerSubsidy: true,
      }),
    );
  });

  it('PKV: Eigenanteil als eigene Zeile und Fläche statt KV/PV, Arbeitgeberzuschüsse in den Kosten', async () => {
    renderPage({ healthInsuranceType: 'PRIVATE', privateMonthlyCarePremiumCents: 11_000 });
    const result = screen.getByRole('region', { name: 'Ergebnis' });
    await waitFor(() => expect(within(result).getByText('PKV-Eigenanteil')).toBeInTheDocument());
    expect(within(result).queryByText('Krankenversicherung')).toBeNull();
    // Prämie 650 €, Zuschuss KV 270 €, PV 55 € → Eigenanteil 325 €
    expect(within(result).getByText(`−325,00${NBSP}€`)).toBeInTheDocument();
    expect(screen.getByTestId('employer-employerSubsidyHealthCents')).toHaveTextContent(
      `Zuschuss zur PKV 270${NBSP}€`,
    );
    expect(screen.getByTestId('employer-employerSubsidyCareCents')).toHaveTextContent(
      `Zuschuss zur Pflegepflichtversicherung 55${NBSP}€`,
    );
    expect(screen.queryByTestId('employer-flatRateTaxCents')).toBeNull();
    expect(within(result).getByText(/Private Krankenversicherung:/)).toBeInTheDocument();

    const chart = await chartEl();
    await waitFor(() => expect(chart.querySelector('path[data-layer="privatePremium"]')).not.toBeNull());
    expect(chart.querySelector('path[data-layer="health"]')).toBeNull();
    expect(chart.querySelector('path[data-layer="care"]')).toBeNull();
    const legend = screen.getByRole('list', { name: 'Legende' });
    expect(within(legend).getByText('PKV-Eigenanteil')).toBeInTheDocument();
    expect(within(legend).queryByText('Krankenversicherung')).toBeNull();
  });

  it('Geburtsjahr statt Alter: leer wird nicht gesendet, Eingabe schon', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByTestId('net-amount');
    expect(received.netSalary.at(-1)).not.toHaveProperty('birthYear');
    expect(received.netSalary.at(-1)).not.toHaveProperty('age');
    await user.type(screen.getByLabelText(/Geburtsjahr/), '1964');
    await waitFor(() => expect(received.netSalary.at(-1)).toMatchObject({ birthYear: 1964 }));
  });

  it('Rechtskreis nur bis 2024, Standard aus dem Bundesland', async () => {
    const user = userEvent.setup();
    renderPage();
    expect(screen.queryByRole('radiogroup', { name: /Rechtskreis/ })).toBeNull();

    await user.selectOptions(screen.getByLabelText('Abrechnungsjahr'), '2023');
    await user.selectOptions(screen.getByLabelText('Bundesland'), 'SN');
    expect(screen.getByRole('radio', { name: 'Rechtskreis Ost' })).toHaveAttribute('aria-checked', 'true');
    await waitFor(() => expect(received.netSalary.at(-1)).toMatchObject({ year: 2023, federalState: 'SN' }));
    expect(received.netSalary.at(-1)).not.toHaveProperty('pensionLegalArea');

    await user.selectOptions(screen.getByLabelText('Bundesland'), 'BE');
    expect(screen.getByRole('radio', { name: 'Rechtskreis West' })).toHaveAttribute('aria-checked', 'true');
    expect(await screen.findByText(/Rechtskreis angenommen:/)).toBeInTheDocument();

    await user.click(screen.getByRole('radio', { name: 'Rechtskreis Ost' }));
    await waitFor(() => expect(received.netSalary.at(-1)).toMatchObject({ pensionLegalArea: 'EAST' }));
  });

  it('markiert vorläufige Jahre mit Badge an der Jahresauswahl', async () => {
    renderPage({ year: 2027 });
    expect(await screen.findByText('vorläufig')).toBeInTheDocument();
    expect(screen.getByLabelText('Abrechnungsjahr')).toHaveAccessibleDescription(/vorläufig/);
  });

  it('Faktor nur bei Steuerklasse IV, Freibetrag mit ELStAM-Beschriftung', async () => {
    const user = userEvent.setup();
    renderPage();
    expect(screen.getByLabelText('Steuerfreibetrag pro Jahr (ELStAM)')).toBeInTheDocument();
    expect(screen.queryByLabelText(/Faktor/)).toBeNull();
    await user.click(screen.getByRole('radio', { name: 'Steuerklasse IV' }));
    expect(screen.getByLabelText(/Faktor/)).toBeInTheDocument();
  });
});
