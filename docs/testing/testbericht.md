# Testbericht QA

Stand: 04.12.2026 · Prüfer: QA (unabhängig) · Umgebung: Agenten-Sandbox (Linux, JDK 11 ohne `javac`-Binary, Node 22,
npm- und PyPI-Zugang, **kein** Maven Central/Gradle-Portal, `web_fetch` rate-limitiert).

## 1. Zusammenfassung

| Bereich | Ergebnis |
|---|---|
| Amtlicher Lohnsteuer-Abgleich 2025/2026 | **15/15 Fälle centgenau** (LSTLZZ, SOLZLZZ, BK) auf PAP-Ebene, **13/13** über die fachliche Eingabe |
| Unit-/Integrations-Tests `pap-codegen`, `tax-engine`, `payroll-core` | 18 / 35 / 80 bestanden, 0 Fehler (inkl. 15 neuer QA-Tests) |
| Backend-Mapper gegen generierte Modelle (openapi-generator 7.14.0) | kompiliert; 9/9 Mapper-Tests bestanden |
| Frontend | `npm ci`, `generate:api`, `typecheck`, `lint`, `test` (74/74, davon 5 neu), `build` grün |
| API-Contract | Redocly 2.87.0: gültig, 2 Warnungen |
| SV-Formeln | differentielle Nachrechnung 30.000 Fälle: 0 Abweichungen |
| Robustheit | Zufallstest 40.000 Eingaben: 0 Ausnahmen, 0 Invariantenverletzungen |
| Befunde | 0 kritisch, 1 hoch, 4 mittel, 7 niedrig (Details `review-befunde.md`); 1 Bug behoben |

## 2. Was wie geprüft wurde

### 2.1 Build-Ersatz für die reinen Java-Module

Gradle ist in der Sandbox nicht lauffähig. Ersatz (außerhalb des Repos, in `/tmp`):

1. `java -m jdk.compiler/com.sun.tools.javac.Main --release 11` für `pap-codegen`.
2. `PapCodegen src/main/pap → /tmp/gen` (wie Task `generatePap`), 7 PAP-Klassen + `GeneratedPaps`.
3. `tax-engine` (handgeschrieben + generiert) und `payroll-core` mit `--release 11` kompiliert → CLAUDE.md Regel 8 erfüllt.
4. Die **JUnit-Tests im Repo** wurden mit einem minimalen Ersatz-Harness ausgeführt: eigene Klassen
   `org.junit.jupiter.api.{Test,Tag,Assumptions,Assertions,io.TempDir}` und eine Teilmenge von
   `org.assertj.core.api.Assertions` (nur die im Repo genutzten Methoden) plus reflektiver Runner. Der Harness wurde
   gegengeprüft (absichtlich verfälschter CSV-Wert → Test schlägt mit klarer Meldung fehl).
   *Einschränkung:* Semantik von AssertJ/JUnit nur nachgebildet (z. B. Ganzzahlvergleich `long`/`int`), keine
   Parametrisierung, keine Lifecycle-Extensions. Der echte Lauf erfolgt erst mit `./gradlew test`.

### 2.2 Amtlicher Abgleich Lohnsteuer (BMF-Schnittstelle)

* URL-Schema: `https://www.bmf-steuerrechner.de/interface/<Jahr>Version1.xhtml?code=<Code>&LZZ=…&RE4=…&STKL=…` (GET,
  Antwort XML). Der Code (Stand 12/2026: `LSt2026ext`, gilt auch für `2025Version1`) wird auf der Einstiegsseite nach
  Bestätigung angezeigt und ist in öffentlichen Beispielen dokumentiert; der frühere Code aus LstGen/
  `bmf-steuerrechner-api` (`Lohn2019`) ist veraltet, `LSt2025ext` existiert nicht.
* Abrufe: einzeln, insgesamt 15 erfolgreiche Berechnungsabrufe, 1 Abruf mit ungültigem Code (`LSt2025ext`) und 2 Verfügbarkeitsprüfungen (2023-Schnittstelle, Pseudocode 2024).
  Nutzung ausschließlich zu Programmtests gemäß Hinweis des BMF.
* Fälle: 2026 – StKl I (kinderlos), I+ZKF 1, III+ZKF 1, V, VI, Jahr 54.000 €, PKV mit `PKPVAGZ` (Soli in der
  Milderungszone), Sachsen, IV mit Faktor 0,950 + ZKF 2 + PVA 1; 2025 – I, III+ZKF 1, V, Jahr 54.000 € Sachsen,
  PKV (`PKV = 2`), IV mit Faktor.
* Ergebnis: alle 15 Fälle **centgenau identisch** mit der tax-engine. Abgelegt in
  `tax-engine/src/test/resources/bmf-reference/{2025,2026}.csv`, geprüft durch `BmfReferenceTest` (`@Tag("bmf-verified")`).
* Zusätzlich `payroll-core/.../tax/BmfMappingReferenceTest` (`bmf-verified`): dieselben Fälle aus fachlichen Eingaben
  (z. B. PKV-Prämie 600 € davon PV 100 € → errechneter Zuschuss 300 € → `PKPVAGZ`) – alle gleich. Damit sind auch
  `PapInputMapper` und die Zuschussberechnung für den PAP amtlich abgesichert.
* Drei Werte des bisher unverifizierten `LohnsteuerReferenceTest` sind jetzt amtlich bestätigt (2025/2026 Monat
  4.500 €, 2026 Jahr 54.000 €); Javadoc ergänzt.
* Nicht möglich: 2020–2023 (Schnittstelle bietet nur die zwei aktuellen Jahre), 07/2023–2024 und 2027 (kein PAP).
* Werkzeug für Wiederholung/Erweiterung: `tools/bmf-reference/fetch.py` (stdlib, `--code`, `--dry-run`, Pause ≥ 1 s);
  offline gegen eine Beispielantwort getestet.

### 2.3 Review gegen Anforderungen, ADRs und Spec

* PAP-Mapping je Jahr gegen `<INPUT>`-Kommentare aller XML: siehe `review-befunde.md`, „ohne Befund“ + B1.
* SV-Rechengrößen: jeder Wert des `HardcodedParameterRepository` gegen die Tabellen 1–7 des Rechengrößen-Dokuments.
* SV-Formeln: unabhängige Python-Implementierung aus Abschnitt 3.2, 5.3, 5.4, 6 und 8 (ohne Blick in den Java-Code
  geschrieben) gegen 30.000 zufällige Java-Ergebnisse (2020–2027, Minijob/Übergangsbereich A+B/regulär, Sachsen,
  Zuschlag/Abschläge, Ost/West, RV/AV-frei): 0 Abweichungen. Hinweis: Das belegt *Code = Dokument*, nicht
  *Dokument = Gesetz*; die Rechtsauslegung (offene Punkte 3.1–3.4) bleibt Restrisiko.
* ADR 0005 Nr. 1–12 stichprobenartig im Code nachvollzogen (422 auch bei Minijob, `provisional` 2027, Rundung PV,
  YEARLY, Berlin, Netto/Auszahlung, Freibetrag, Alter, `PARENT_IMPLIED`, PKV-400, strukturierte Hinweise).
* Gradle: `settings.gradle.kts`, Root- und Modul-Skripte, Version Catalog gelesen. `generatePap` ist korrekt als
  `JavaExec` mit Inputs/Outputs, `srcDir(...).builtBy(generatePap)` und `compileJava.dependsOn`; `openApiGenerate` mit
  identischen Optionen wie oben; Catalog-Versionen konsistent (Boot 3.5.6, springdoc 2.8.9, JUnit 5.12.2, AssertJ 3.27.3,
  openapi-generator 7.14.0). Befund B3 (kein `--release 11`).
* Spring: Interfaces mit openapi-generator **7.14.0** und den Optionen aus `backend/build.gradle.kts` erzeugt; Modelle +
  `mapping/*` mit Annotations-Stubs kompiliert, Mapper-Tests ausgeführt; Controller-Signaturen manuell verglichen.
* Spec-Änderungen nach der Entwicklung: `payoutCents`-Beschreibung → Backend-Meldung passte, Frontend-Text nicht (B6,
  behoben); 400 bei `getYearParameters` → generiert + behandelt, Test ergänzt (B7).

### 2.4 Zusätzliche Tests (neu im Repo)

| Datei | Inhalt | ausgeführt |
|---|---|---|
| `tax-engine/src/test/java/.../BmfReferenceTest.java` + `resources/bmf-reference/*.csv` | 15 amtliche Fälle | ja (Harness) |
| `payroll-core/src/test/java/.../tax/BmfMappingReferenceTest.java` | 13 amtliche Fälle über fachliche Eingabe, 9 Tests | ja (Harness) |
| `payroll-core/src/test/java/.../NetSalaryInvariantsTest.java` | Netto-Formel, Nicht-Negativität, KiSt-Rundung (4.608 Kombinationen), LSt-Monotonie, PAP-Grenzmonate, Übergangsbereich 09/10 2022 | ja (Harness) |
| `backend/src/test/java/.../web/CalculationControllerTest.java` | + `yearOutsideRangeOrNotNumericIs400` | **nein** (Spring) |
| `frontend/src/features/calculator/NoticeList.test.ts` | Hinweistexte, Spec-Codes, PKV-Selbstzahler | ja (Vitest) |

## 3. Nicht prüfbar

* `./gradlew build` (Abhängigkeitsauflösung, Plugin-Verhalten, Task-Graph, `-Xlint`-Ausgabe), Gradle-Wrapper-JAR fehlt weiterhin.
* Spring-Kontext: `@WebMvcTest`, `@SpringBootTest`, Bean Validation zur Laufzeit, Content-Negotiation
  `application/problem+json`, CORS, Actuator, Swagger UI.
* Docker-Images, `docker compose`, nginx-Proxy.
* Frontend im echten Browser (Layout, Tastaturbedienung, Diagramm-Interaktion); nur jsdom-Tests.
* Amtlicher Abgleich 2020–2023; SV-Werte gegen externe Beitragsrechner (TK/AOK/vdek/Minijob-Zentrale).

## 4. Restrisiken

1. **Versorgungswerk-Mitglieder** (B1) erhalten ab 2025 zu hohe Lohnsteuer und zu hohes Netto.
2. **Spiegel-PAPs 2020–2023** nur durch unabhängige Nachrechnung (StKl I) plausibilisiert (B2).
3. **Rechtsauslegung SV** (Rundung PV-Abschläge im Übergangsbereich, Fassung A je Zweig, Minijob-RV) nicht gegen
   amtliche Rechner geprüft (offene Punkte 3.1–3.4).
4. **2027-Werte vorläufig** (PNOG, RV-Satz, Faktor F, Pauschsteuer) – mit Hinweis gekennzeichnet; PAP 2027 fehlt.
5. **Erster echter Gradle-/Spring-Lauf** steht aus (B4) – Fehler in Build-Verdrahtung oder Spring-Konfiguration sind
   möglich, obwohl Code und generierte Signaturen zusammenpassen.

## 5. Was lokal auszuführen ist

```bash
gradle wrapper --gradle-version 8.14.3          # einmalig (gradle-wrapper.jar fehlt)
./gradlew build                                  # alle Java-Tests inkl. bmf-verified und Spring-Tests
./gradlew :tax-engine:test --tests '*BmfReferenceTest'
cd frontend && npm ci && npm run typecheck && npm run lint && npm test && npm run build
npx @redocly/cli@2.87.0 lint
# optional, nur zu Programmtests, Code von der BMF-Seite:
python3 tools/bmf-reference/fetch.py --code <CODE> --years 2025 2026
```
