import createClient from 'openapi-fetch';
import type { paths } from './generated/schema';

/**
 * Löst die Basis-URL auf. `PUBLIC_API_BASE_URL` darf absolut oder relativ sein;
 * relative Angaben werden gegen die Seiten-URL aufgelöst (nötig für `new Request()` außerhalb des Browsers).
 */
export function resolveBaseUrl(configured: string | undefined, origin: string | undefined): string {
  const raw = configured && configured.trim() !== '' ? configured.trim() : '/';
  const base = origin ? new URL(raw, origin).toString() : raw;
  // openapi-fetch hängt Pfade wie `/api/v1/...` an – abschließenden Schrägstrich entfernen.
  return base.replace(/\/+$/, '');
}

const origin = typeof window !== 'undefined' ? window.location.origin : undefined;

export const apiClient = createClient<paths>({
  baseUrl: resolveBaseUrl(import.meta.env.PUBLIC_API_BASE_URL, origin),
  // `fetch` erst beim Aufruf auflösen, damit Test-Interceptoren (MSW) greifen.
  fetch: (request) => globalThis.fetch(request),
});
