# Frontend-Architektur

React 18 + TypeScript (strict), gebaut mit Rsbuild. Das Frontend ist eine reine Darstellungsschicht:
**alle Beträge** (Lohnsteuer, Soli, Kirchensteuer, Sozialabgaben, Netto, Arbeitgeberkosten, Kurvenpunkte)
liefert das Backend. Bedienung und Gestaltung folgen dem abgestimmten HTML-Prototyp (Apple-Stil).

## Komponenten

```mermaid
flowchart TB
  App[App<br/>QueryClientProvider] --> Page[CalculatorPage]
  Page --> Inputs[InputsPanel]
  Page --> Result[ResultPanel]
  Page --> Chart[NetCurveChart]
  Page --> Table[BreakdownTable]
  Page --> Dock[NetDock]
  Inputs --> Seg[SegmentedControl]
  Inputs --> Stepper
  Inputs --> Switch
  Inputs --> Money[MoneyInput]
  Result --> Err[ErrorNotice]
  Result --> Notices[NoticeList]
  Chart --> Geo[[curveGeometry.ts<br/>reine Funktionen]]
```

| Komponente | Aufgabe |
|---|---|
| `CalculatorPage` | Hält den Formularzustand, baut Requests, verdrahtet Queries, Layout (Karten, Grid, Dock) |
| `InputsPanel` | Abrechnungsjahr (aus `GET /years`, Status markiert, Badge „vorläufig“ bei `parametersProvisional`), Monat/Jahr, Brutto (Feld + Slider), Steuerklasse I–VI, Kinderfreibeträge (0–6, 0,5er-Schritte), Kinder unter 25, Bundesland, Geburtsjahr (leer = API nimmt 30 Jahre), Rechtskreis RV/AV West/Ost (nur Jahre ≤ 2024, Standard aus dem Bundesland), Kirchensteuer, KV gesetzlich/freiwillig/privat (PKV: Gesamtbeitrag, PV-Anteil – Pflicht bei AG-Zuschuss, Inline-Validierung –, Zuschuss mit Höchstbeträgen aus den Rechengrößen), „Weitere Angaben“ (eingeklappt: Abrechnungsmonat, RV/AV-Pflicht, Elterneigenschaft, geldwerter Vorteil, Steuerfreibetrag pro Jahr (ELStAM), Faktor nur bei Steuerklasse IV) |
| `ResultPanel` | Großes Netto (Feder-Animation), Kennzahlen inkl. Auszahlung, Abzüge-Balken (Auszahlung, geldwerter Vorteil, Abzüge), Tabelle Monat/Jahr (PKV-Eigenanteil als eigene Zeile), Arbeitgeberkosten (inkl. PKV-/PPV-Zuschuss und Pauschalsteuer, falls geliefert), PAP-Version; Fehler als `role="alert"` |
| `NoticeList` | `notices[]` der API: bekannte Codes (`PROVISIONAL_PARAMETERS`, `PARENT_IMPLIED`, `LEGAL_AREA_ASSUMED`, `PKV_SELF_PAYER`, `MINIJOB`, `TRANSITION_ZONE`, `YEARLY_WITH_MIDYEAR_CHANGE`) mit Überschrift und Symbol, Text = `message` des Servers (Ersatztext, falls leer); unbekannte Codes als „Hinweis: message“ |
| `NetCurveChart` | Selbst gezeichnetes SVG: gestapelte Flächen in € pro Monat über dem Jahresbrutto 0–130.000 €: unten **Auszahlung** (`payoutCents`, blau), darüber geldwerter Vorteil (`netCents − payoutCents`, grau, nur falls > 0), dann RV, AV, KV, PV bzw. PKV-Eigenanteil (`privatePremiumCents`), LSt, Soli, KiSt. Legende zeigt nur vorhandene Flächen. BBG-Linien (RV/AV Ost bis 2024 je nach Rechtskreis) mit Tooltip (Monatswert, „vorläufig“, Höchstzuschuss PKV), Faustformel-Linie, Markierung, Scrubben per Pointer; Größe per `ResizeObserver` |
| `BreakdownTable` | Betrag, Anteil, kumuliert, Zwischensummen „Sozialversicherung gesamt“ / „Steuern gesamt“, Netto; bei geldwertem Vorteil zusätzlich Vorteil und Auszahlung |
| `NetDock` | Durchscheinende Netto-Leiste auf schmalen Bildschirmen (`IntersectionObserver`) |
| `SegmentedControl` | Radiogruppe mit Feder-Thumb, Pfeiltasten/Pos1/Ende, Ziehen über die Segmente |

## Datenfluss

```mermaid
sequenceDiagram
  participant U as Nutzer
  participant F as Formularzustand (CalculatorForm)
  participant M as formState.ts (rein)
  participant D as useDebouncedValue
  participant Q as TanStack Query
  participant A as API (openapi-fetch)
  U->>F: Eingabe / Slider / Scrubben
  F->>M: toNetSalaryRequest(form)
  F->>M: toCurveRequest(form) (ohne Brutto)
  M->>D: Request (150 ms) / Kurven-Request (300 ms)
  D->>Q: queryKey = Request-Objekt
  Q->>A: POST /calculations/net-salary
  Q->>A: POST /calculations/net-salary/curve (nur wenn sich Nicht-Brutto-Felder ändern)
  A-->>Q: NetSalaryResult / NetSalaryCurve (Cent)
  Q-->>U: Anzeige (Formatierung in lib/format.ts)
```

* **Formular → Request** ist eine reine Funktion (`toNetSalaryRequest`). Ungültige Eingaben (Schema-Grenzen aus
  `openapi.yaml`) ergeben `null` → keine Anfrage. Optionale Felder werden nur gesendet, wenn gesetzt
  (z. B. Zusatzbeitrag leer = Durchschnitt des Jahres laut API).
* **Kurve separat:** `toCurveRequest` setzt Brutto auf 0 und Zeitraum auf Monat. Da TanStack Query Keys strukturell
  vergleicht, lösen Slider und Scrubben keine neue Kurvenanfrage aus.
* `keepPreviousData` hält das letzte Ergebnis sichtbar, bis das neue da ist (kein Flackern).
* Rechengrößen (`GET /years/{year}/parameters`) liefern BBG-Linien (inkl. Ost), Ø-Zusatzbeitrag, Höchstzuschüsse
  des Arbeitgebers zur PKV/PPV und `provisionalFields` (Kennzeichnung „vorläufig“ im Tooltip).
* Optionale Eingaben werden nur gesendet, wenn gesetzt: `birthYear` (sonst rechnet die API mit 30 Jahren; `age` wird
  nicht mehr gesendet), `pensionLegalArea` (nur bei Jahren ≤ 2024 und nur, wenn vom Bundesland abweichend gewählt –
  ein Bundeslandwechsel setzt die Wahl zurück). PKV mit Arbeitgeberzuschuss ohne PV-Anteil gilt als ungültig
  (ADR 0005 Nr. 11) → Inline-Fehler, keine Anfrage.
* Fachliche Fehler (4xx) werden nicht wiederholt. `PAP_NOT_AVAILABLE` →
  „Für 2024 liegt der amtliche Programmablaufplan nicht vor.“ plus `detail` des Servers.

## Geld und Formatierung

* Cent als ganzzahlige `number` an allen Schnittstellen; Formatierung ausschließlich mit
  `Intl.NumberFormat('de-DE')` in `src/lib/format.ts`.
* Eingaben werden ohne Gleitkomma in Cent geparst (`parseEuroToCents`).
* Abgeleitete Anzeigewerte: Anteile in %, Jahreswert = 12 × Monat (bzw. ÷ 12) in der Ergebnistabelle.
* Die Faustformel `0,53 × Brutto + 502 €` ist eine gekennzeichnete Orientierungslinie, keine Berechnung.

## Barrierefreiheit und Bewegung

* Alle Felder mit `<label>` bzw. `aria-labelledby`; Segment-Controls als `radiogroup` mit Roving Tabindex;
  Stepper als `spinbutton` (Pfeiltasten).
* Netto-Ergebnis in einer `aria-live="polite"`-Region (exakter Betrag, nicht die Animation).
* Federn (`lib/spring.ts`, SwiftUI-artig `response`/`damping`) springen bei `prefers-reduced-motion` sofort ans Ziel;
  `prefers-reduced-transparency` schaltet die Glas-Optik des Docks ab. Light/Dark über `light-dark()`.

## Tests

| Datei | Inhalt |
|---|---|
| `src/lib/format.test.ts` | Euro-/Prozentformatierung, Parsing deutscher Zahlen, Cent ohne Gleitkomma |
| `src/features/calculator/formState.test.ts` | Formular → `NetSalaryRequest`/`NetSalaryCurveRequest`, Validierung (Geburtsjahr, PV-Anteil bei AG-Zuschuss, Faktor nur IV), Rechtskreis ≤ 2024, Monat ↔ Jahr, Wiederherstellen |
| `src/features/calculator/chart/curveGeometry.test.ts` | Stapeln (Auszahlung unten, geldwerter Vorteil darüber, PKV-Eigenanteil statt KV/PV), SVG-Pfade, Skalen, Faustformel, Einrasten |
| `src/features/calculator/CalculatorPage.test.tsx` | Rendering mit MSW-Fixtures, Request-Mapping, Kurve nicht neu geladen beim Slider, PAP_NOT_AVAILABLE, Grafik (Auszahlungs-/Vorteilsfläche, PKV-Fläche, Legende, BBG-Tooltip), Notices, PV-Anteil-Validierung, Geburtsjahr, Rechtskreis, Badge „vorläufig“, Tastatur |
| `src/api/api.test.ts` | Basis-URL, Fehlertexte, Retry-Regel |

MSW-Handler (`test/msw/`) antworten mit schemakonformen Fixtures (Typen aus dem generierten Schema). Sie leiten
aus der Anfrage Testantworten ab (geldwerter Vorteil → Auszahlung, PKV → Eigenanteil/Zuschüsse/`PKV_SELF_PAYER`,
Berlin ≤ 2024 → `LEGAL_AREA_ASSUMED`) und lehnen PKV mit Zuschuss ohne PV-Anteil wie die API mit 400 ab.

## Offene Punkte / Wünsche an die API

* Erledigt mit API-Revision (ADR 0005): `payoutCents`/`privatePremiumCents` je Kurvenpunkt, Höchstzuschuss PKV,
  BBG Ost, strukturierte `notices`.
* `employmentType` je Kurvenpunkt wird noch nicht visualisiert (denkbar: Markierung Minijob/Übergangsbereich).
* `birthMonth` wird nicht abgefragt (API-Standard Januar); ein Monatsfeld wäre bei Altersgrenzen genauer.
* Ob `employer.totalCostCents` die PKV-Zuschüsse enthält, ist im Schema nicht beschrieben; die UI listet sie nur auf.
