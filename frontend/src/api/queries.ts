import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { ApiError } from './errors';
import { calculateNetSalary, calculateNetSalaryCurve, fetchYearParameters, fetchYears } from './endpoints';
import type { NetSalaryCurveRequest, NetSalaryRequest } from './types';

export const queryKeys = {
  years: ['years'] as const,
  parameters: (year: number, month: number) => ['year-parameters', year, month] as const,
  netSalary: (request: NetSalaryRequest | null) => ['net-salary', request] as const,
  curve: (request: NetSalaryCurveRequest | null) => ['net-salary-curve', request] as const,
};

/** Fachliche Fehler (4xx) nicht wiederholen, Netzwerk-/Serverfehler höchstens zweimal. */
export function shouldRetry(failureCount: number, error: unknown): boolean {
  if (error instanceof ApiError && error.status >= 400 && error.status < 500) return false;
  return failureCount < 2;
}

export function useYears() {
  return useQuery({
    queryKey: queryKeys.years,
    queryFn: ({ signal }) => fetchYears(signal),
    staleTime: Infinity,
    retry: shouldRetry,
  });
}

export function useYearParameters(year: number, month: number) {
  return useQuery({
    queryKey: queryKeys.parameters(year, month),
    queryFn: ({ signal }) => fetchYearParameters(year, month, signal),
    staleTime: Infinity,
    retry: shouldRetry,
  });
}

/** Einzelberechnung. `request === null` (ungültige Eingabe) löst keine Anfrage aus. */
export function useNetSalary(request: NetSalaryRequest | null) {
  return useQuery({
    queryKey: queryKeys.netSalary(request),
    queryFn: ({ signal }) => calculateNetSalary(request as NetSalaryRequest, signal),
    enabled: request !== null,
    placeholderData: keepPreviousData,
    staleTime: 5 * 60_000,
    retry: shouldRetry,
  });
}

/** Kurve für die Grafik – hängt nicht vom gewählten Brutto ab und wird daher selten neu geladen. */
export function useNetSalaryCurve(request: NetSalaryCurveRequest | null) {
  return useQuery({
    queryKey: queryKeys.curve(request),
    queryFn: ({ signal }) => calculateNetSalaryCurve(request as NetSalaryCurveRequest, signal),
    enabled: request !== null,
    placeholderData: keepPreviousData,
    staleTime: 5 * 60_000,
    retry: shouldRetry,
  });
}
