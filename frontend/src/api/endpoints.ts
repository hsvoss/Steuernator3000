import { apiClient } from './client';
import { toApiError } from './errors';
import type {
  NetSalaryCurve,
  NetSalaryCurveRequest,
  NetSalaryRequest,
  NetSalaryResult,
  YearInfo,
  YearParameters,
} from './types';

/** Dünne, typsichere Wrapper um die generierten Pfade. Fehler werden als `ApiError` geworfen. */

export async function fetchYears(signal?: AbortSignal): Promise<YearInfo[]> {
  const { data, error, response } = await apiClient.GET('/api/v1/years', { signal });
  if (data === undefined) throw toApiError(response.status, error);
  return data;
}

export async function fetchYearParameters(
  year: number,
  month: number,
  signal?: AbortSignal,
): Promise<YearParameters> {
  const { data, error, response } = await apiClient.GET('/api/v1/years/{year}/parameters', {
    params: { path: { year }, query: { month } },
    signal,
  });
  if (data === undefined) throw toApiError(response.status, error);
  return data;
}

export async function calculateNetSalary(
  body: NetSalaryRequest,
  signal?: AbortSignal,
): Promise<NetSalaryResult> {
  const { data, error, response } = await apiClient.POST('/api/v1/calculations/net-salary', {
    body,
    signal,
  });
  if (data === undefined) throw toApiError(response.status, error);
  return data;
}

export async function calculateNetSalaryCurve(
  body: NetSalaryCurveRequest,
  signal?: AbortSignal,
): Promise<NetSalaryCurve> {
  const { data, error, response } = await apiClient.POST('/api/v1/calculations/net-salary/curve', {
    body,
    signal,
  });
  if (data === undefined) throw toApiError(response.status, error);
  return data;
}
