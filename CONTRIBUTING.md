# Mitwirken an Steuernator3000

Verbindliche Konventionen für Code und Fachlogik stehen in [`CLAUDE.md`](CLAUDE.md). Dieses Dokument regelt
den Arbeitsablauf.

## Branching

* `main` ist jederzeit baubar und grün; direkte Pushes sind nicht vorgesehen.
* Arbeit erfolgt in kurzlebigen Branches, benannt nach Typ und Thema:
  * `feat/<thema>` – neue Funktion (z. B. `feat/pap-2027`)
  * `fix/<thema>` – Fehlerkorrektur
  * `docs/<thema>`, `ci/<thema>`, `build/<thema>`, `refactor/<thema>`, `test/<thema>`
* Integration über Pull Request mit mindestens einem Review. Merge per **Squash**, die PR-Überschrift wird zur
  Commit-Nachricht und muss daher selbst ein Conventional Commit sein.
* Branches nach dem Merge löschen.

## Commit-Nachrichten: Conventional Commits

Format: `<typ>(<bereich>): <kurzbeschreibung>` – Beschreibung im Imperativ, ohne Punkt am Ende.

| Typ | Verwendung |
|---|---|
| `feat` | neue Funktion |
| `fix` | Fehlerkorrektur |
| `docs` | nur Dokumentation |
| `test` | Tests/Referenzfälle |
| `refactor` | Umbau ohne Verhaltensänderung |
| `build` | Gradle, npm, Abhängigkeiten, Docker |
| `ci` | GitHub Actions, Dependabot |
| `chore` | sonstige Pflege |

Bereiche: `api`, `pap-codegen`, `tax-engine`, `payroll-core`, `backend`, `frontend`, `docs`, `ci`.

Beispiele:

```
feat(tax-engine): PAP 2027 einbinden
fix(payroll-core): Übergangsbereich-Faktor F für 2024 korrigieren
docs(adr): ADR 0005 Supabase als Parameterquelle
```

Breaking Changes (z. B. inkompatible API-Änderung) mit `!` kennzeichnen (`feat(api)!: …`) und im Body mit
`BREAKING CHANGE:` erläutern.

## Definition of Done

Ein Pull Request ist fertig, wenn:

1. **Tests grün:** `./gradlew build` und im Frontend `npm run typecheck`, `npm run lint`, `npm test`,
   `npm run build` laufen fehlerfrei (lokal: `make test`; in der CI: Workflow `CI`).
2. **Spec gelintet:** Änderungen an `api/openapi.yaml` bestehen `make lint-api` (Redocly). API-Änderungen
   beginnen immer in der Spec (Contract First); generierter Code wird nicht eingecheckt.
3. **Referenzfälle bei Fachänderungen:** Jede Änderung an Steuer- oder SV-Logik bzw. an Rechengrößen wird durch
   Referenzfälle unter `docs/testing/` und entsprechende Tests belegt (Lohnsteuer: Abgleich mit dem
   BMF-Lohnsteuerrechner). Jeder neue Parameterwert trägt eine Quellenangabe.
4. **ADR bei Architekturentscheidungen:** Neue Module, Technologien, Schnittstellen- oder Persistenzentscheidungen
   werden als ADR unter `docs/architecture/adr/NNNN-titel.md` dokumentiert (Status, Kontext, Entscheidung,
   Konsequenzen).
5. **Regeln eingehalten:** Kein `double`/`float` für Geld, keine handgeschriebenen Steuerformeln, reine
   Java-Module bleiben mit Java 11 Sprachniveau kompilierbar.
6. **Doku aktuell:** README, Fachdoku und ggf. `tax-engine/src/main/pap/README.md` sind nachgezogen.

## Lokale Prüfung vor dem Push

```bash
make test
make lint-api
```

## Abhängigkeiten

Dependabot öffnet wöchentlich PRs für Gradle, npm (`frontend/`) und GitHub Actions. Versionen von Java-
Abhängigkeiten werden ausschließlich in `gradle/libs.versions.toml` gepflegt.
