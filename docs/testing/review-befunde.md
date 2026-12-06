# Review-Befunde (QA)

Stand: 04.12.2026 · Reviewer: QA (unabhängig) · Gegenstand: alle Module, `api/openapi.yaml`, Gradle/CI, Doku.
Methode und Belege: `docs/testing/testbericht.md`.

Schweregrade: **kritisch** = falsche Ergebnisse für viele Nutzer oder Build/Start unmöglich · **hoch** = falsche Ergebnisse
für eine realistische Nutzergruppe ohne Hinweis · **mittel** = Qualitäts-/Prozesslücke mit Fehlerrisiko · **niedrig** =
Doku, Kosmetik, Wartbarkeit.

## Übersicht

| # | Schwere | Kurzbeschreibung | Status |
|---|---|---|---|
| B1 | hoch | Versorgungswerk-Mitglieder ab 2025 falsch (KRV = 1, Beiträge fehlen im Netto) | offen – Spec-Entscheidung nötig |
| B2 | mittel | PAP 2020–2023 (Spiegel-XML) amtlich nicht abgleichbar | offen – Restrisiko, manuelle Stichproben |
| B3 | mittel | Java-11-Regel (CLAUDE.md Nr. 8) wird vom Build nicht erzwungen | offen |
| B4 | mittel | Gradle-Build, Spring-Kontext und Controller-Tests wurden noch nie ausgeführt | offen – lokal ausführen |
| B5 | mittel | PKV: gesamte Prämie als Basisabsicherung (`PKPV`) | bekannt (ADR 0005 Nr. 11), Hinweis fehlt in der API |
| B6 | niedrig | Frontend-Ersatztext/Fixture `PKV_SELF_PAYER` widersprach geänderter Spec (`payoutCents`) | **behoben** + Test |
| B7 | niedrig | Spec: Test für 400 bei `getYearParameters` (Jahr) fehlte | **Test ergänzt** (nicht ausführbar in Sandbox) |
| B8 | niedrig | Zusatzbeitrag ohne 2-Nachkommastellen-Regel, PAP erwartet 2 Stellen | offen |
| B9 | niedrig | `EmployerCosts.totalCostCents`: Beschreibung ohne Pauschsteuer, Implementierung mit | offen |
| B10 | niedrig | Redocly-Warnungen (`Cents` ungenutzt, `listSupportedYears` ohne 4xx) | offen |
| B11 | niedrig | Standardmonat 12 macht 2023 in der UI standardmäßig unberechenbar | offen |
| B12 | niedrig | Doppelte PAP-Suche in `NetSalaryCalculator.requirePap` und `PapRegistry.find` | offen |

## Details

### B1 – hoch – Mitglieder berufsständischer Versorgungswerke ab 2025

* **Fundstelle:** `payroll-core/.../tax/PapInputMapper.java` (`KRV = pensionInsured ? 0 : 1` ab 2025);
  `api/openapi.yaml` `NetSalaryRequest.pensionInsured`; `SocialInsuranceCalculator` (RV-AN = 0).
* **Beleg:** XML-Kommentar `KRV` in `Lohnsteuer2025.xml`/`Lohnsteuer2026.xml`: „0 = … in der gesetzlichen
  Rentenversicherung **oder einer berufsständischen Versorgungseinrichtung** pflichtversichert oder bei Befreiung …
  freiwillig versichert“. `pap-eingabeparameter.md` nennt die Lücke, die API nicht.
* **Wirkung:** Ein angestellter Arzt/Anwalt/Architekt setzt naheliegend `pensionInsured = false` → `KRV = 1` →
  Teilbetrag RV der Vorsorgepauschale entfällt → **Lohnsteuer zu hoch**; zugleich fehlt der Versorgungswerkbeitrag
  (AN-Hälfte) im Abzug → **Netto zu hoch**. Kein Hinweis an den Nutzer.
* **Empfehlung:** Spec um `pensionScheme: [STATUTORY, PROFESSIONAL, NONE]` erweitern (PROFESSIONAL → KRV 0 ab 2025,
  KRV 2 bis 2024; Beitrag wie GRV-Satz bis BBG, AG-Zuschuss § 172a SGB VI); bis dahin Beschreibung von
  `pensionInsured` präzisieren und Hinweis-Code (z. B. `PENSION_NOT_INSURED_ASSUMED`) ausgeben.

### B2 – mittel – PAP 2020–2023 nicht amtlich abgeglichen

* **Fundstelle:** `tax-engine/src/main/pap/Lohnsteuer2020…2023BisJuni.xml` (Spiegel `taxcalcs/taxxmls`).
* **Beleg:** `https://www.bmf-steuerrechner.de/interface/2023Version1.xhtml?…` → Fehlerseite „Das von Ihnen angegebene
  Jahr steht zur Berechnung nicht zur Verfügung“; die Schnittstelle bedient nur 2025 und 2026. Auch die Pseudocodes
  2024 sind beim BMF nicht mehr abrufbar (`Lohnsteuer2024.xml.xhtml` → „Pseudocode existiert nicht“; bestätigt die
  Angaben in `pap/README.md`).
* **Bewertung:** Die Werte stimmen mit der unabhängigen Python-Nachrechnung der Entwickler (nur StKl I, kinderlos) überein;
  StKl II–VI, PKV, Faktor und Sachsen sind für diese Jahre nur durch die Codegleichheit mit 2025/2026 plausibilisiert.
* **Empfehlung:** Je Jahr 3–5 Stichproben manuell im BMF-Webrechner (`/bl/bl2021/…`, `/bl/bl2022/…`, `/bl/bl2023/…`)
  rechnen, Eingaben + Ergebnis + Screenshot im PR ablegen und als Stufe A übernehmen (Teststrategie 3.3).

### B3 – mittel – Java-11-Sprachniveau wird nicht erzwungen

* **Fundstelle:** `build.gradle.kts` (Toolchain 21 für alle Subprojekte, kein `options.release`).
* **Wirkung:** Records, Switch-Expressions oder Text-Blocks in `pap-codegen`/`tax-engine`/`payroll-core` kompilieren in
  Gradle und CI, brechen aber die Sandbox-Prüfbarkeit (CLAUDE.md Regel 8) – unbemerkt.
* **Empfehlung:** In den drei reinen Modulen `tasks.withType<JavaCompile> { options.release.set(11) }` (Toolchain 21
  bleibt). Hinweis: Testquellen dann ebenfalls Java 11 (aktuell erfüllt).

### B4 – mittel – Nicht ausgeführte Bausteine

* Gradle-Build (Task-Verdrahtung `generatePap`/`openApiGenerate`, Version-Catalog-Auflösung), `@WebMvcTest`-
  und `@SpringBootTest`-Tests, Docker-Images und die UI im Browser konnten in keiner bisherigen Umgebung laufen
  (kein Maven Central). Die Gradle-Skripte sind plausibel (siehe Testbericht), der erste lokale Lauf ist aber der
  eigentliche Integrationstest. **Empfehlung:** vor dem ersten Merge `./gradlew build` lokal und in CI.

### B5 – mittel – PKV-Basisanteil

* **Fundstelle:** `PapInputMapper` (`PKPV = privateMonthlyPremiumCents`), ADR 0005 Nr. 11.
* **Wirkung:** Enthält die Prämie Wahlleistungen/Krankentagegeld, ist die Vorsorgepauschale zu hoch → LSt zu niedrig.
  Die Vereinfachung ist dokumentiert, erscheint aber nicht als Hinweis in der Antwort.
* **Empfehlung:** Hinweis im Text von `PKV_SELF_PAYER` oder eigener Code; mittelfristig `privateBasicPremiumCents` (S4).

### B6 – niedrig – Frontend-Text zu `payoutCents` (behoben)

* **Fundstelle:** `frontend/src/features/calculator/NoticeList.tsx` (Ersatztext `PKV_SELF_PAYER`),
  `frontend/test/msw/fixtures.ts`.
* **Problem:** Nach der Spec-Änderung überweist der Arbeitgeber dem Selbstzahler die **volle Prämie** (Eigenanteil +
  Zuschüsse); der Text sagte „den Eigenanteil“. Backend-Meldung war bereits korrekt.
* **Behebung:** Text und Fixture angepasst; neuer Test `NoticeList.test.ts` (5 Tests, u. a. Abgleich aller Spec-Codes).

### B7 – niedrig – 400 bei `getYearParameters` (Pfadparameter)

* Generiertes Interface (7.14.0) enthält `@Min(2020) @Max(2027)` am Pfadparameter und `produces … application/problem+json`;
  `ProblemDetailsAdvice` behandelt `ConstraintViolationException`, `HandlerMethodValidationException` und Typfehler →
  400 `VALIDATION_FAILED`. Getestet war nur `month = 13`. **Ergänzt:** `yearOutsideRangeOrNotNumericIs400` (2019, 2028,
  `abc`) in `CalculationControllerTest` – in der Sandbox nicht ausführbar.

### B8 – niedrig – Zusatzbeitrag mit beliebig vielen Nachkommastellen

* **Fundstelle:** `api/openapi.yaml` `HealthInsurance.additionalContributionRatePercent` (kein `multipleOf`),
  `PapInputMapper` (`KVZ` ungerundet). PAP-Kommentar: „mit 2 Dezimalstellen“.
* **Beleg:** Die generierten PAPs verarbeiten mehr Stellen ohne Fehler (`2.123`, `2.9999999999`, `0.0000001` geprüft,
  2020–2026); ein konkreter Cent-Unterschied zur 2-stelligen Eingabe wurde nicht gefunden (`2.9999999999` ≙ `3.00`:
  beide 658,16 €). Das Risiko ist theoretisch, die SV rechnet aber mit dem ungerundeten Satz, der PAP laut BMF mit
  2 Stellen – das ist eine unnötige Inkonsistenz.
* **Empfehlung:** `multipleOf: 0.01` in der Spec bzw. fachliche Validierung (max. 2 Nachkommastellen → 400).

### B9 – niedrig – `totalCostCents`

* Spec: „Brutto + Arbeitgeberanteile“; `NetSalaryOutput.employerTotalCostCents()` addiert zusätzlich die Minijob-
  Pauschsteuer. Inhaltlich richtig (Kosten des AG) → Beschreibung anpassen.

### B10 – niedrig – Redocly

* `npx @redocly/cli@2.87.0 lint`: gültig, 2 Warnungen (`Cents` ungenutzt; `listSupportedYears` ohne 4xx-Antwort).
  Empfehlung: `Cents` per `$ref` nutzen oder entfernen; 500-Problem für `/years` beschreiben oder Regel lokal abschalten.

### B11 – niedrig – Standardmonat 12

* `month` fehlt → 12. Für 2023 ist 12/2023 ohne PAP → 422, obwohl 01–06/2023 rechenbar sind (Jahresstatus `PARTIAL`).
  Empfehlung UI: bei `PARTIAL` den letzten verfügbaren Monat vorauswählen bzw. Hinweis neben der Monatsauswahl.

### B12 – niedrig – Duplizierte PAP-Suche

* `NetSalaryCalculator.requirePap` wiederholt `PapRegistry.find`; `LohnsteuerEngine` könnte `find(YearMonth)`
  öffentlich anbieten. Rein Wartbarkeit.

## Geprüft und ohne Befund

* PAP-Eingabe-Mapping je Jahr gegen die `<INPUT>`-Kommentare aller 7 XML (KRV 0/1/2 bis 2023 bzw. 0/1 ab 2025, PKV
  0/1/2 bis 2025 bzw. 0/1 ab 2026, PKPV/PKPVAGZ Monatsbeträge, ALV nur 2026, PVA ab 2025 im Repo, ZKF nur StKl I–IV,
  af/f nur StKl IV, R, PVS, PVZ, LZZFREIB/JFREIB).
* Amtlicher Abgleich 15 Fälle 2025/2026 (PAP-Ebene) und 13 Fälle über die fachliche Eingabe: **alle centgenau gleich**.
* SV-Rechengrößen im `HardcodedParameterRepository` = Tabellen in `sozialversicherung-rechengroessen.md` (alle Perioden).
* SV-Formeln: differentielle Nachrechnung (unabhängige Python-Implementierung aus dem Rechengrößen-Dokument, 30.000
  Zufallsfälle 2020–2027, GKV, alle Zweige/Fassungen/Minijob): 0 Abweichungen.
* Rundung: HALF_UP je Zweig, BE auf Cent, KiSt abgerundet, LZZFREIB aufgerundet – wie dokumentiert.
* Jahres-/Monatswechsel: PAP- und Parameterwechsel 05/06 2022, 09/10 2022, 06/07 2023, 12/2024, 01/2027.
* Backend-Mapper kompilieren gegen die mit openapi-generator 7.14.0 (Optionen aus `backend/build.gradle.kts`)
  erzeugten Modelle; Controller-Signaturen entsprechen `CalculationApi`/`MetadataApi`.
* Frontend gegen aktuelle Spec: `npm ci`, `generate:api`, `typecheck`, `lint`, `test`, `build` grün.
