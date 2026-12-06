# Teststrategie Steuernator3000

Stand: 04.12.2026 · Verantwortlich: QA · Bezug: `CLAUDE.md`, ADR 0001–0005, `docs/requirements/anforderungen.md`

## 1. Ziele und Qualitätsmaßstab

| Bereich | Maßstab | Nachweis |
|---|---|---|
| Lohnsteuer, Soli, KiSt-Bemessungsgrundlage | **centgenau wie das BMF** | amtliche Referenzfälle aus der BMF-Schnittstelle (`bmf-verified`) |
| Sozialversicherung | centgenau nach SGB IV/V/VI/XI/III und § 2 BVV | Referenzbeispiele R1–R10 (`sozialversicherung-rechengroessen.md` Abschn. 10) + differentielle Nachrechnung |
| Rechtsstand | richtiger PAP / Parametersatz je `YearMonth` | Grenzmonat-Tests (Jahres- und unterjährige Wechsel) |
| Contract | Implementierung = `api/openapi.yaml` | generierte Interfaces/Typen, Controller-Slice-Tests, Redocly-Lint |
| Ehrlichkeit | Zeiträume ohne PAP → 422, nie schätzen | Tests je fehlendem Zeitraum |

## 2. Testpyramide je Modul

| Modul | Unit (Basis) | Integration | Referenz/Golden Master | Werkzeug |
|---|---|---|---|---|
| `pap-codegen` | Parser (Variablen, Konstanten, Methoden, `IF/ELSE`, Kommentare), Emitter (Typen, Literale, Javadoc) | Generieren **und Kompilieren** aller Repo-XML (`PapCodegenCompileTest`) | – | JUnit 5, AssertJ, `javax.tools` |
| `tax-engine` | `PapRegistry` (Gültigkeiten, Lücken, Überschneidung), `PapValues` (Konvertierung) | `LohnsteuerEngine` mit jeder generierten Klasse | **`BmfReferenceTest` (`bmf-verified`)**, `LohnsteuerReferenceTest` (`unverified-reference`) | JUnit 5, CSV-Ressourcen |
| `payroll-core` | `SocialInsuranceCalculator` je Zweig/Fassung, `PersonalAttributes`, `ChurchTaxCalculator`, `PapInputMapper` je PAP-Jahr, `HardcodedParameterRepository` | `NetSalaryCalculator` Ende-zu-Ende inkl. Validierung, Hinweise, Kurve | **`BmfMappingReferenceTest` (`bmf-verified`)**: fachliche Eingabe → PAP-Eingaben → amtlicher Wert; R1–R10; Invarianten (`NetSalaryInvariantsTest`) | JUnit 5 |
| `backend` | Mapper (`NetSalaryMapperTest`, `MetadataMapperTest`) gegen generierte Modelle | `@WebMvcTest` Controller-Slice (400/404/422, Problem Details, CORS) | Smoke-Test `@SpringBootTest` (Kontext, Health, Spec, 1 Berechnung) | Spring Boot Test, MockMvc |
| `frontend` | `formState`, `format`, `curveGeometry`, `describeNotice`, API-Fehlerabbildung | `CalculatorPage` mit MSW (Request-Mapping, Entprellung, Fehlerfälle) | – (Zahlen kommen vom Backend) | Vitest, Testing Library, MSW |
| Contract | – | Typecheck gegen generierte TS-Typen, Kompilieren gegen generierte Spring-Interfaces | Redocly-Lint | openapi-typescript, openapi-generator 7.14.0 |

Faustregel: Fachlogik wird **unterhalb** von Spring getestet (schnell, Java-11-kompatibel, in der Agenten-Sandbox
lauffähig). Spring-Tests prüfen nur Verdrahtung, Validierung und Fehlerformat. Browser-E2E ist für v1 nicht vorgesehen
(Restrisiko, siehe Testbericht).

## 3. Referenzfall-Konzept (Golden Master)

### 3.1 Stufen der Belastbarkeit

| Stufe | Tag / Ort | Herkunft | Darf bei Abweichung geändert werden? |
|---|---|---|---|
| **A – amtlich** | `@Tag("bmf-verified")`, `tax-engine/src/test/resources/bmf-reference/<jahr>.csv` | Antwort der BMF-Schnittstelle, unverändert | **Nein.** Abweichung = Fehler in XML, Generator oder Mapping. |
| **B – unabhängig nachgerechnet** | `@Tag("unverified-reference")`, z. B. `LohnsteuerReferenceTest`, SV-Fälle R1–R10 | eigene Herleitung aus Gesetz/Tarif bzw. Sekundärquelle (lohn-info.de) | Nur mit dokumentierter Begründung und Review durch QA |
| **C – Charakterisierung** | übrige Tests | Ist-Verhalten der Implementierung | ja, mit Begründung im PR |

### 3.2 Amtlicher Abgleich mit der BMF-Schnittstelle

* Schnittstelle: `https://www.bmf-steuerrechner.de/interface/<Jahr>Version1.xhtml?code=<Code>&<PAP-Eingaben>`; Antwort
  XML mit `ausgaben/ausgabe[@name=LSTLZZ|SOLZLZZ|BK]`. Der Code wird auf
  <https://www.bmf-steuerrechner.de/interface/einganginterface.xhtml> nach Bestätigung angezeigt.
* **Nutzungsbedingungen:** ausschließlich Programmtests, keine Abwicklung von Berechnungen, nicht gewerblich. Daher:
  kleine feste Fallliste, Abruf nur manuell durch Menschen/QA mit `tools/bmf-reference/fetch.py` (Pause ≥ 1 s),
  **nie in CI**, Ergebnisse als CSV einchecken.
* Verfügbarkeit: Das BMF bietet die Schnittstelle nur für die **zwei aktuellen Jahre** an (Stand 12/2026: 2025, 2026).
  `2023Version1` antwortet mit „Jahr steht zur Berechnung nicht zur Verfügung“. Ältere PAPs (2020–2023, Spiegel-XML)
  sind damit **nicht** amtlich abgleichbar → Stufe B (siehe 3.3).
* Ablauf je neuem PAP-Jahr (z. B. 2027): XML ablegen → Registry → `fetch.py` um das Jahr erweitern (Eingabe-Semantik
  gegen die `<INPUT>`-Kommentare prüfen) → CSV erzeugen → `BmfReferenceTest.FILES` ergänzen → PR mit Diff der CSV.
* Die gleichen amtlichen Fälle werden in `BmfMappingReferenceTest` aus **fachlichen** Eingaben (Steuerklasse, Kinder,
  Bundesland, PKV-Prämie …) nachgestellt. Damit ist auch die PAP-Eingabebelegung amtlich abgesichert.

### 3.3 Umgang mit unverifizierten Referenzen

1. Kennzeichnen mit `@Tag("unverified-reference")` und Quelle/Herleitung im Javadoc.
2. Sobald ein amtlicher Wert vorliegt: Fall nach Stufe A übernehmen; bei Abweichung gilt **immer** der amtliche Wert,
   die Stufe-B-Herleitung wird korrigiert und der Unterschied in `review-befunde.md` dokumentiert.
3. Für Jahre ohne Schnittstelle (2020–2023): Stichproben über die BMF-Webrechner `bl/bl20xx` (manuell, Screenshot +
   Eingaben im PR) oder BMF-Prüftabellen; bis dahin gelten die Spiegel-XML als Restrisiko.
4. Unverifizierte Tests laufen im normalen Build mit (sie sichern gegen Regressionen); Abweichungen werden aber nicht
   „weggepatcht“, sondern untersucht.

## 4. Definition of Done (QA-Sicht, ergänzt `CONTRIBUTING.md`)

* [ ] Fachliche Änderung hat eine Rechtsgrundlage mit Quelle in `docs/domain/` bzw. `docs/requirements/`.
* [ ] Neue/geänderte Rechengröße: Wert + Quelle im `HardcodedParameterRepository`, Test in `HardcodedParameterRepositoryTest`;
      vorläufige Werte `provisional`.
* [ ] Neuer PAP: XML unverändert eingecheckt, Registry ergänzt, **mindestens 8 amtliche Fälle** (StKl I/III/V/VI, Monat
      und Jahr, PKV, Sachsen, Faktorverfahren) in `bmf-reference/<jahr>.csv`, `BmfMappingReferenceTest` ergänzt.
* [ ] Grenzmonate getestet (letzter Monat alt / erster Monat neu), inkl. 422 für Lücken.
* [ ] API-Änderung: zuerst `api/openapi.yaml`, Redocly-Lint ohne Fehler, Backend kompiliert gegen generierte Interfaces,
      `npm run typecheck` grün, Frontend-Texte/Fixtures an geänderte Beschreibungen angepasst.
* [ ] `./gradlew build` und `npm ci && npm run typecheck && npm run lint && npm test && npm run build` grün.
* [ ] Reine Java-Module mit `--release 11` kompilierbar (CLAUDE.md Regel 8).
* [ ] Kein `double`/`float` für Geld; keine Eingabewerte im Log.

## 5. Testdatenkatalog

### 5.1 Lohnsteuer – amtlich (Stufe A)

| ID | Zeitraum | PAP-Eingaben (Kurzform) | LSTLZZ | SOLZLZZ | BK |
|---|---|---|---|---|---|
| 2026-I-M-4500-kinderlos | 2026 | LZZ 2, RE4 4.500 €, StKl I, KVZ 2,90, PVZ 1 | 650,16 € | 0 | 0 |
| 2026-I-M-4500-ZKF1 | 2026 | wie oben, ZKF 1, PVZ 0, R 1 | 658,83 € | 0 | 409,08 € |
| 2026-III-M-4500-ZKF1 | 2026 | StKl III, ZKF 1, R 1 | 306,83 € | 0 | 112,83 € |
| 2026-V-M-2000 | 2026 | StKl V, 2.000 €, PVZ 1 | 298,00 € | 0 | 0 |
| 2026-VI-M-2000 | 2026 | StKl VI, 2.000 €, PVZ 1 | 342,33 € | 0 | 0 |
| 2026-I-J-54000 | 2026 | LZZ 1, 54.000 €, StKl I, PVZ 1, R 1 | 7.802,00 € | 0 | 7.802,00 € |
| 2026-I-M-9000-PKV | 2026 | PKV 1, PKPV 600 €, PKPVAGZ 300 €, R 1 | 2.351,58 € | 78,03 € | 2.351,58 € |
| 2026-I-M-4500-Sachsen | 2026 | PVS 1, PVZ 1, R 1 | 642,91 € | 0 | 642,91 € |
| 2026-IV-M-4500-Faktor | 2026 | StKl IV, af 1, f 0,950, ZKF 2, PVA 1, KVZ 3,10, R 1 | 628,00 € | 0 | 390,50 € |
| 2025-I-M-4500-kinderlos | 2025 | KVZ 2,50, PVZ 1, R 1 | 662,75 € | 0 | 662,75 € |
| 2025-III-M-4500-ZKF1 | 2025 | StKl III, ZKF 1, R 1 | 320,83 € | 0 | 127,00 € |
| 2025-V-M-2000 | 2025 | StKl V, PVZ 1 | 306,33 € | 0 | 0 |
| 2025-I-J-54000-Sachsen | 2025 | LZZ 1, PVS 1, PVZ 1, R 1 | 7.865,00 € | 0 | 7.865,00 € |
| 2025-I-M-9000-PKV | 2025 | PKV 2, PKPV 600 €, R 1 | 2.445,41 € | 93,16 € | 2.445,41 € |
| 2025-IV-M-4500-Faktor | 2025 | StKl IV, af 1, f 0,950, ZKF 2, PVA 1, KVZ 3,10, R 1 | 637,33 € | 0 | 401,41 € |

Maschinenlesbar: `tax-engine/src/test/resources/bmf-reference/2025.csv`, `2026.csv`.

### 5.2 Lohnsteuer – unabhängig nachgerechnet (Stufe B)

`LohnsteuerReferenceTest`: StKl I, kinderlos, R 1, Ø-ZB; Jahresarbeitslohn 30.000/54.000/90.000/150.000 € und Monat
4.500 € für alle PAPs 2020–2026. Davon amtlich bestätigt: 2025/2026 Monat 4.500 €, 2026 Jahr 54.000 €.

### 5.3 Sozialversicherung

| Gruppe | Fälle | Ort |
|---|---|---|
| Übergangsbereich Fassung B | R1–R4 (05/2026; Kinder, kinderlos, Sachsen, 3 Kinder) | `SocialInsuranceCalculatorTest` |
| Übergangsbereich Fassung A | R5 (06/2021) | dto. |
| Regulär, BBG, Sachsen, Abschläge | R6, R7, 1–6 Kinder | dto. |
| Minijob | R8 (an der Grenze), R9 (Mindestbemessung 175 €), RV-Befreiung, 2027 KV-Pauschale 17,5 % | dto. |
| PKV-Zuschuss | R10, getrennte Deckelung, Deckelung durch AE, ohne Zuschuss, Minijob | dto. |
| Grenzwerte | G + 1 ct, OG, 0 €, BBG, Ost/West 2024 vs. 2025 | dto. |
| Rechtsstandswechsel | 09/10 2022 (Formel/Grenzen), 06/07 2023 (PV-Reform), PAP-Grenzen 05/06 2022, 06/07 2023, 12/2024, 01/2027 | `NetSalaryInvariantsTest`, `HardcodedParameterRepositoryTest` |
| Invarianten | 8 Monate × 4 Versicherungsarten × 6 StKl × 12 Bruttowerte × 2 Länder | `NetSalaryInvariantsTest` |

### 5.4 Fachliche Standardpersonen (für manuelle Tests / UI)

| Person | Eingabe | Erwartung (05/2026, monatlich) |
|---|---|---|
| „Ledig NRW“ | 4.500 €, StKl I, 30 J., kinderlos, GKV 2,9 %, ev. | LSt 650,16 €, KiSt 9 % von BK |
| „Familie Bayern“ | 4.500 €, StKl III, 1 Kind, GKV, rk. | LSt 306,83 €, KiSt 8 % von 112,83 € = 9,02 € |
| „PKV Gutverdiener“ | 9.000 €, StKl I, PKV 600 € (davon PV 100 €), Zuschuss | LSt 2.351,58 €, Soli 78,03 €, Zuschuss 250 € + 50 € |
| „Minijob“ | 603 € | keine LSt, RV-AN 21,71 €, AG-Pauschalen |
| „Midijob“ | 1.000 € | R1 |
| „Lücke“ | 07/2023 oder 2027 | HTTP 422 `PAP_NOT_AVAILABLE` |
