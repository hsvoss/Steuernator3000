/**
 * Bequeme Aliasse auf die aus `api/openapi.yaml` generierten Typen.
 * Hier wird nichts von Hand modelliert – nur umbenannt.
 */
import type { components } from './generated/schema';

type Schemas = components['schemas'];

export type NetSalaryRequest = Schemas['NetSalaryRequest'];
export type NetSalaryResult = Schemas['NetSalaryResult'];
export type NetSalaryCurveRequest = Schemas['NetSalaryCurveRequest'];
export type NetSalaryCurve = Schemas['NetSalaryCurve'];
export type CurvePoint = Schemas['CurvePoint'];
export type CurvePointAmounts = Schemas['CurvePointAmounts'];
export type YearInfo = Schemas['YearInfo'];
export type YearParameters = Schemas['YearParameters'];
export type Problem = Schemas['Problem'];
export type PayPeriod = Schemas['PayPeriod'];
export type FederalState = Schemas['FederalState'];
export type HealthInsuranceType = Schemas['HealthInsuranceType'];
export type HealthInsurance = Schemas['HealthInsurance'];
export type Notice = Schemas['Notice'];
export type EmployerCosts = Schemas['EmployerCosts'];
export type PensionLegalArea = NonNullable<NetSalaryRequest['pensionLegalArea']>;
export type EmploymentType = NonNullable<CurvePointAmounts['employmentType']>;
