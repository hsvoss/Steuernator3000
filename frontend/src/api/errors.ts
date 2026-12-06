import type { Problem } from './types';

/** Fehler eines API-Aufrufs mit RFC-9457-Problem-Details (falls vom Server geliefert). */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: Problem | undefined;

  constructor(status: number, problem: Problem | undefined) {
    super(problem?.detail ?? problem?.title ?? `HTTP ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }

  get code(): string | undefined {
    return this.problem?.code;
  }
}

function isProblem(value: unknown): value is Problem {
  return typeof value === 'object' && value !== null && ('title' in value || 'code' in value);
}

export function toApiError(status: number, body: unknown): ApiError {
  return new ApiError(status, isProblem(body) ? body : undefined);
}

export interface ErrorMessage {
  title: string;
  detail?: string;
  hints?: string[];
}

/**
 * Übersetzt einen Fehler in eine nutzerverständliche Meldung.
 * @param year Abrechnungsjahr der Anfrage (für PAP_NOT_AVAILABLE)
 */
export function describeError(error: unknown, year?: number): ErrorMessage {
  if (error instanceof ApiError) {
    const problem = error.problem;
    switch (error.code) {
      case 'PAP_NOT_AVAILABLE':
        return {
          title:
            year !== undefined
              ? `Für ${year} liegt der amtliche Programmablaufplan nicht vor.`
              : 'Für diesen Zeitraum liegt der amtliche Programmablaufplan nicht vor.',
          detail:
            problem?.detail ??
            'Ohne den Programmablaufplan des BMF wird die Lohnsteuer nicht geschätzt. Bitte ein anderes Jahr wählen.',
        };
      case 'VALIDATION_FAILED':
        return {
          title: 'Die Eingaben sind unvollständig oder ungültig.',
          ...(problem?.detail !== undefined && { detail: problem.detail }),
          hints: (problem?.errors ?? []).map((e) => [e.field, e.message].filter(Boolean).join(': ')),
        };
      default:
        return {
          title: problem?.title ?? `Die Berechnung ist fehlgeschlagen (HTTP ${error.status}).`,
          ...(problem?.detail !== undefined && { detail: problem.detail }),
        };
    }
  }
  return {
    title: 'Der Rechenserver ist nicht erreichbar.',
    detail: 'Bitte später erneut versuchen.',
  };
}
