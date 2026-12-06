import { http, HttpResponse } from 'msw';
import type { NetSalaryCurveRequest, NetSalaryRequest } from '../../src/api/types';
import {
  curveFor,
  netSalaryFor,
  papNotAvailableProblem,
  parameters2026Fixture,
  validationProblem,
  yearsFixture,
} from './fixtures';

/** Zuletzt empfangene Anfragen – für Assertions auf das Request-Mapping. */
export const received: { netSalary: NetSalaryRequest[]; curve: NetSalaryCurveRequest[] } = {
  netSalary: [],
  curve: [],
};

export function resetReceived(): void {
  received.netSalary.length = 0;
  received.curve.length = 0;
}

const problemJson = { 'Content-Type': 'application/problem+json' };

/** Wie die API (ADR 0005 Nr. 11): PKV mit AG-Zuschuss ohne PV-Anteil → 400. */
function missingCarePremium(body: NetSalaryRequest): boolean {
  const hi = body.healthInsurance;
  return (
    hi.type === 'PRIVATE' && hi.employerSubsidy !== false && hi.privateMonthlyCarePremiumCents === undefined
  );
}

const carePremiumProblem = () =>
  HttpResponse.json(
    validationProblem('healthInsurance.privateMonthlyCarePremiumCents', 'ist Pflicht bei employerSubsidy'),
    { status: 400, headers: problemJson },
  );

export const handlers = [
  http.get('*/api/v1/years', () => HttpResponse.json(yearsFixture)),

  http.get('*/api/v1/years/:year/parameters', ({ params, request }) => {
    const year = Number(params.year);
    const month = Number(new URL(request.url).searchParams.get('month') ?? 12);
    return HttpResponse.json({ ...parameters2026Fixture, year, month });
  }),

  http.post('*/api/v1/calculations/net-salary', async ({ request }) => {
    const body = (await request.json()) as NetSalaryRequest;
    received.netSalary.push(body);
    if (body.year === 2027) {
      return HttpResponse.json(papNotAvailableProblem(body.year), { status: 422, headers: problemJson });
    }
    if (missingCarePremium(body)) return carePremiumProblem();
    return HttpResponse.json(netSalaryFor(body));
  }),

  http.post('*/api/v1/calculations/net-salary/curve', async ({ request }) => {
    const body = (await request.json()) as NetSalaryCurveRequest;
    received.curve.push(body);
    if (body.baseRequest.year === 2027) {
      return HttpResponse.json(papNotAvailableProblem(body.baseRequest.year), {
        status: 422,
        headers: problemJson,
      });
    }
    if (missingCarePremium(body.baseRequest)) return carePremiumProblem();
    return HttpResponse.json(curveFor(body.baseRequest));
  }),
];
