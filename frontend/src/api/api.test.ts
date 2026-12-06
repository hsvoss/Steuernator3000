import { describe, expect, it } from 'vitest';
import { resolveBaseUrl } from './client';
import { ApiError, describeError } from './errors';
import { shouldRetry } from './queries';

describe('resolveBaseUrl', () => {
  it('nutzt standardmäßig die Seiten-URL', () => {
    expect(resolveBaseUrl(undefined, 'http://localhost:3000')).toBe('http://localhost:3000');
    expect(resolveBaseUrl('', 'https://rechner.example')).toBe('https://rechner.example');
  });

  it('übernimmt absolute und relative Basis-URLs', () => {
    expect(resolveBaseUrl('https://api.example/', 'http://localhost:3000')).toBe('https://api.example');
    expect(resolveBaseUrl('/backend/', 'http://localhost:3000')).toBe('http://localhost:3000/backend');
  });
});

describe('describeError', () => {
  it('PAP_NOT_AVAILABLE nennt das Jahr', () => {
    const err = new ApiError(422, { code: 'PAP_NOT_AVAILABLE', title: 'PAP fehlt', status: 422 });
    expect(describeError(err, 2024).title).toBe('Für 2024 liegt der amtliche Programmablaufplan nicht vor.');
  });

  it('VALIDATION_FAILED listet die Feldfehler', () => {
    const err = new ApiError(400, {
      code: 'VALIDATION_FAILED',
      title: 'Ungültig',
      errors: [{ field: 'grossCents', message: 'muss ≥ 0 sein' }],
    });
    expect(describeError(err).hints).toEqual(['grossCents: muss ≥ 0 sein']);
  });

  it('Netzwerkfehler', () => {
    expect(describeError(new TypeError('Failed to fetch')).title).toBe(
      'Der Rechenserver ist nicht erreichbar.',
    );
  });

  it('wiederholt fachliche Fehler nicht', () => {
    expect(shouldRetry(0, new ApiError(422, undefined))).toBe(false);
    expect(shouldRetry(0, new ApiError(503, undefined))).toBe(true);
    expect(shouldRetry(2, new TypeError('x'))).toBe(false);
  });
});
