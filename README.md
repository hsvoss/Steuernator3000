# Steuernator3000

Brutto-Netto-Rechner für Arbeitnehmer in Deutschland, Abrechnungsjahre **2020–2027**.

* **Steuern centgenau wie das BMF:** Lohnsteuer, Solidaritätszuschlag und die Bemessungsgrundlage der
  Kirchensteuer werden beim Build aus dem offiziellen XML-Pseudocode der Programmablaufpläne (PAP) des
  Bundesministeriums der Finanzen generiert. Steuerformeln werden nie von Hand nachgebaut.
* **Sozialabgaben exakt nach Gesetz:** KV, RV, PV, AV nach SGB IV/V/VI/XI/III inklusive Minijob
  (§ 8 SGB IV) und Übergangsbereich (§ 20 Abs. 2a SGB IV), getrennt nach Arbeitnehmer- und Arbeitgeberanteil,
  centgenau gerundet je Versicherungszweig.
* **Unterjährige Rechtsänderungen** (z. B. PAP 2022 ab Juni, Übergangsbereich 10/2022, PV-Reform 07/2023)
  werden je Lohnzahlungszeitraum (`YearMonth`) aufgelöst.

### Abdeckung und bekannte Lücken

| Zeitraum | Lohnsteuer/Soli/KiSt | Sozialversicherung |
|---|---|---|
| 01/2020 – 06/2023 | ✔ PAP vorhanden | ✔ |
| **07/2023 – 12/2024** | ✖ PAP-XML nicht verfügbar | ✔ |
| 2025, 2026 | ✔ PAP vorhanden | ✔ |
| **2027** | ✖ PAP-XML noch nicht veröffentlicht | ✔ (soweit Rechengrößen bekannt) |

Für Zeiträume ohne PAP antwortet die API mit HTTP **422** und Code `PAP_NOT_AVAILABLE`, statt zu schätzen.
Details: [`tax-engine/src/main/pap/README.md`](tax-engine/src/main/pap/README.md).

> **Keine Steuerberatung.** Die Ergebnisse dienen der Information und ersetzen weder eine Lohnabrechnung
> noch eine steuerliche oder rechtliche Beratung. Für die Richtigkeit wird keine Gewähr übernommen.

## Architektur in Kürze

```
frontend (React, Rsbuild) ──HTTP/JSON──▶ backend (Spring Boot 3.5)
                                            │
                                            ▼
                                       payroll-core ──▶ ParameterRepository (hartkodiert → später Supabase)
                                            │
                                            ▼
                                       tax-engine  ◀── pap-codegen (BMF-PAP-XML → Java, beim Build)
```

* **Contract First:** `api/openapi.yaml` ist die einzige Quelle der Schnittstelle. Spring-Interfaces und
  TypeScript-Typen werden daraus generiert und nicht eingecheckt.
* **Rechengrößen** (Beitragssätze, Bemessungsgrenzen, Minijob-/Übergangsbereichsgrenzen) liegen gebündelt
  hinter `ParameterRepository` in `payroll-core`. Geplant ist die **Auslagerung nach Supabase**, sodass neue
  Werte ohne Release gepflegt werden können (ADR 0003).
* Geld ist überall Ganzzahl in Cent (`long`/`int64`) bzw. `BigDecimal` in Rechnungen – nie `double`.

Mehr: [`docs/architecture/overview.md`](docs/architecture/overview.md) und die ADRs unter
[`docs/architecture/adr/`](docs/architecture/adr/).

## Voraussetzungen

| Werkzeug | Version | Wofür |
|---|---|---|
| JDK | 21 (z. B. Eclipse Temurin) | Backend und Java-Module |
| Gradle | 8.14.x, **nur einmalig** | Erzeugt `gradle/wrapper/gradle-wrapper.jar` |
| Node.js | 22 (inkl. npm) | Frontend, API-Lint |
| Docker (optional) | mit Compose v2 | Container-Start |
| GNU Make (optional) | | Kurzbefehle aus dem `Makefile` |

## Quickstart

### 1. Einmalig: Gradle-Wrapper vervollständigen

Die Skripte `gradlew`/`gradlew.bat` und `gradle/wrapper/gradle-wrapper.properties` sind eingecheckt,
die Binärdatei `gradle/wrapper/gradle-wrapper.jar` fehlt noch (sie konnte in der Entstehungsumgebung nicht
heruntergeladen werden). Einmalig mit einem lokal installierten Gradle erzeugen und anschließend committen:

```bash
gradle wrapper --gradle-version 8.14.3      # oder: make wrapper
git add gradle/wrapper/gradle-wrapper.jar gradlew gradlew.bat
```

Danach wird nur noch `./gradlew` verwendet. Die CI erzeugt das JAR automatisch, falls es fehlt.

### 2. Bauen und testen

```bash
make setup          # Wrapper prüfen, npm ci, API-Client generieren
make build          # ./gradlew build + Frontend-Build
make test           # Gradle-Tests, Typecheck, Lint, Vitest
make lint-api       # api/openapi.yaml mit Redocly CLI prüfen
```

Ohne Make:

```bash
./gradlew build                     # generiert PAP-Klassen + API-Interfaces, kompiliert, testet
cd frontend && npm ci && npm run generate:api && npm test && npm run build
npx @redocly/cli@2.87.0 lint        # nutzt redocly.yaml im Repo-Root
```

### 3. Lokal starten

```bash
make run-backend    # ./gradlew :backend:bootRun → http://localhost:8080 (Swagger UI: /swagger-ui.html)
make run-frontend   # npm run dev im Ordner frontend
```

### 4. Mit Docker

```bash
make docker-up      # docker compose up --build
```

* Frontend: <http://localhost:3000> (nginx, leitet `/api/*` an das Backend weiter)
* Backend: <http://localhost:8080> (Healthcheck: `/actuator/health`)

## Projektstruktur

```
.
├── api/openapi.yaml          # API-Contract (OpenAPI 3.0.3) – einzige Quelle der Schnittstelle
├── pap-codegen/              # Generator BMF-PAP-XML → Java (nur JDK)
├── tax-engine/               # Generierte PAP-Klassen, PapRegistry, Fassade LohnsteuerEngine
│   └── src/main/pap/         # Original-PAP-XML-Dateien des BMF
├── payroll-core/             # Sozialversicherung, Kirchensteuer, Brutto-Netto, Rechengrößen
├── backend/                  # Spring Boot REST-API (+ Dockerfile)
├── frontend/                 # React + TypeScript + Rsbuild (+ Dockerfile, nginx.conf)
├── docs/                     # Anforderungen, Architektur/ADRs, Fachdomäne, Teststrategie
├── tools/                    # Hilfsskripte
├── gradle/                   # Version Catalog, Wrapper-Konfiguration
├── .github/                  # CI-Workflow, Dependabot, PR-Vorlage
├── docker-compose.yml        # Backend (8080) + Frontend (3000)
├── Makefile                  # Entwickler-Kommandos
└── redocly.yaml              # Lint-Regeln für den API-Contract
```

## Teamrollen und Arbeitsweise

Jede fachliche Änderung durchläuft vier Stufen:

1. **Requirements** – Requirements Engineer beschreibt Anforderung und Rechtsgrundlage in `docs/requirements/`
   bzw. `docs/domain/` (mit Quelle: Gesetz, BMF-Schreiben, Rechengrößenverordnung).
2. **Contract** – Architekt/Lead passt bei Bedarf `api/openapi.yaml` an; Architekturentscheidungen werden als
   ADR festgehalten.
3. **Implementierung** – Tax Developer (`pap-codegen`, `tax-engine`), Backend Developer (`payroll-core`,
   `backend`), Frontend Developer (`frontend`), DevOps (Build, CI, Container).
4. **QA** – Tester pflegt Referenzfälle in `docs/testing/` (Abgleich mit dem BMF-Lohnsteuerrechner) und
   prüft Pull Requests gegen die Definition of Done.

Details zu Branching, Commits und Definition of Done: [`CONTRIBUTING.md`](CONTRIBUTING.md).
Konventionen für Menschen und KI-Agenten: [`CLAUDE.md`](CLAUDE.md).

## Lizenz

Proprietär. © Steuernator3000 – alle Rechte vorbehalten. *(Platzhalter: Lizenzinhaber und -bedingungen
sind noch festzulegen.)*

Die BMF-Programmablaufpläne sind amtliche Werke des Bundesministeriums der Finanzen.
