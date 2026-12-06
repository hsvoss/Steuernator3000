# Steuernator3000 – Frontend

React-18-Oberfläche des Brutto-Netto-Rechners. Rechnet **nichts selbst**: alle Beträge kommen von der
Steuernator3000-API. Der API-Client wird aus [`../api/openapi.yaml`](../api/openapi.yaml) generiert (ADR 0001).

| Thema              | Technik                                                                |
| ------------------ | ---------------------------------------------------------------------- |
| Build / Dev-Server | Rsbuild 2 (`@rsbuild/core`, `@rsbuild/plugin-react`)                   |
| Sprache            | TypeScript 5.9 (`strict`, `noUncheckedIndexedAccess`)                  |
| API-Client         | `openapi-typescript` (Typen) + `openapi-fetch` (Client)                |
| Datenfluss         | TanStack Query 5, Eingaben entprellt (150 ms Berechnung, 300 ms Kurve) |
| Tests              | Vitest + Testing Library + MSW (jsdom)                                 |
| Qualität           | ESLint 10 (flat config, typescript-eslint, react-hooks) + Prettier     |

## Schnellstart

```bash
npm ci                 # Node ≥ 22.12
npm run dev            # http://localhost:3000, /api → http://localhost:8080 (Backend)
```

`predev`, `prebuild`, `pretest` und `pretypecheck` führen automatisch `npm run generate:api` aus.
Die generierte Datei `src/api/generated/schema.d.ts` ist in `.gitignore` und wird nie von Hand bearbeitet.

## Scripts

| Script                            | Zweck                                                  |
| --------------------------------- | ------------------------------------------------------ |
| `npm run generate:api`            | Typen aus `../api/openapi.yaml` erzeugen               |
| `npm run dev`                     | Dev-Server mit Proxy `/api` → `localhost:8080`         |
| `npm run build`                   | Produktions-Build nach `dist/`                         |
| `npm run preview`                 | `dist/` lokal ausliefern                               |
| `npm test`                        | Vitest (einmalig), `npm run test:watch` im Watch-Modus |
| `npm run lint`                    | ESLint                                                 |
| `npm run typecheck`               | `tsc --noEmit`                                         |
| `npm run format` / `format:check` | Prettier                                               |

## Konfiguration

| Variable              | Standard                | Bedeutung                                           |
| --------------------- | ----------------------- | --------------------------------------------------- |
| `PUBLIC_API_BASE_URL` | `/` (relativ zur Seite) | Basis-URL der API, z. B. `https://api.example.org/` |

Rsbuild liest `PUBLIC_*`-Variablen aus der Umgebung bzw. `.env`/`.env.local` und stellt sie unter
`import.meta.env` bereit.

## Struktur

```
src/
  api/                  generierter Client + dünne Wrapper
    generated/          (generiert, nicht eingecheckt)
    client.ts           openapi-fetch-Client, Basis-URL
    endpoints.ts        typsichere Aufrufe, Fehler → ApiError
    errors.ts           Problem Details → Meldung (z. B. PAP_NOT_AVAILABLE)
    queries.ts          TanStack-Query-Hooks
    types.ts            Aliasse auf generierte Schema-Typen
  components/           SegmentedControl, Switch, Stepper, MoneyInput
  features/calculator/  Seite, Formularzustand, Ergebnis, Grafik
    chart/              curveGeometry.ts (reine Funktionen), NetCurveChart, BreakdownTable
  lib/                  format.ts (Intl de-DE), spring.ts (Feder-Animation), Hooks
  styles/app.css        Apple-Stil, Light/Dark, reduced motion/transparency
test/                   Vitest-Setup, MSW-Handler und Fixtures
```

Details zu Komponenten und Datenfluss: [`docs/architecture/frontend.md`](../docs/architecture/frontend.md).

## Regeln

- Geld ist überall **ganzzahlige Cent** (`number`). Umrechnung in Euro nur in `src/lib/format.ts`.
  Eingaben werden ohne Gleitkomma-Umweg in Cent geparst (`parseEuroToCents`).
- Keine Steuer- oder Beitragsformeln im Frontend. Erlaubt sind nur Anzeige-Umrechnungen
  (Anteile in %, Monat × 12) und die als solche gekennzeichnete Faustformel-Linie im Diagramm.
- API-Änderungen beginnen in `api/openapi.yaml`; danach `npm run generate:api`.
