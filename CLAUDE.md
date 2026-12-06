# Steuernator3000 – Arbeitskonventionen

Diese Datei gilt für alle Menschen und KI-Agenten, die in diesem Repository arbeiten.

## Ziel

Brutto-Netto-Rechner für Deutschland, Abrechnungsjahre 2020–2027.

* **Steuern centgenau wie das BMF:** Lohnsteuer, Solidaritätszuschlag und Bemessungsgrundlage der
  Kirchensteuer werden ausschließlich aus dem offiziellen XML-Pseudocode des
  Programmablaufplans (PAP) generiert. Niemals Steuerformeln von Hand nachbauen.
* **Sozialabgaben exakt nach Gesetz:** SGB IV (Übergangsbereich § 20 Abs. 2a, Geringfügigkeit § 8),
  SGB V (KV), SGB VI (RV), SGB XI (PV), SGB III (AV). Rundung auf Cent kaufmännisch je Beitrag
  und je Versicherungszweig, getrennt für Arbeitnehmer- und Arbeitgeberanteil.

## Monorepo

| Pfad | Inhalt | Technik |
|---|---|---|
| `api/openapi.yaml` | **Einzige Quelle** der Schnittstelle (Contract First) | OpenAPI 3.0.3 |
| `pap-codegen/` | Generator BMF-PAP-XML → Java | Java, nur JDK |
| `tax-engine/` | Generierte PAP-Klassen + Fassade `LohnsteuerEngine` | Java, nur JDK |
| `payroll-core/` | Sozialversicherung, Kirchensteuer, Brutto-Netto-Orchestrierung, Rechengrößen je Jahr | Java, nur JDK |
| `backend/` | Spring Boot REST-API, implementiert generierte Interfaces | Spring Boot 3.5, Java 21 |
| `frontend/` | React-App | React 18, TypeScript, Rsbuild, Client generiert aus OpenAPI |
| `docs/` | Anforderungen, Architektur (ADRs), Fachdomäne, Teststrategie | Markdown |
| `tools/` | Hilfsskripte (z. B. Abgleich mit BMF-Schnittstelle) | |

Paket-Präfix Java: `de.steuernator`.

## Regeln

1. **Geld nie als `double`/`float`.** Java: `long` Cent an Schnittstellen, `BigDecimal` in Rechnungen.
   TypeScript: Cent als `number` (Ganzzahl), Formatierung erst in der Anzeige.
2. **Contract First.** API-Änderungen beginnen in `api/openapi.yaml`. Server-Interfaces und Modelle
   (Spring) sowie TS-Typen (Frontend) werden generiert, nie von Hand geschrieben oder eingecheckt.
3. **Rechengrößen nur an einer Stelle.** Alle Beitragssätze, Bemessungsgrenzen und Grenzen stehen in
   `payroll-core` hinter dem Interface `ParameterRepository` (vorerst hartkodiert in
   `HardcodedParameterRepository`). Später wird eine Supabase-Implementierung ergänzt.
   Jeder Wert trägt einen Quellenhinweis.
4. **Unterjährige Rechtsänderungen** werden über `YearMonth` aufgelöst (z. B. PAP 2022 ab Juni,
   PV-Reform 07/2023, Übergangsbereich 10/2022).
5. **Fehlende Rechtsgrundlagen offen ausweisen.** Gibt es für einen Zeitraum keinen PAP, antwortet die
   API mit HTTP 422 und Code `PAP_NOT_AVAILABLE`, statt zu schätzen.
6. **Tests zuerst für Fachlogik.** JUnit 5 + AssertJ. Referenzfälle unter `docs/testing/`.
7. Sprache: Code und Bezeichner Englisch, Fachbegriffe in Javadoc/Doku Deutsch; PAP-Variablennamen
   bleiben im Original (z. B. `RE4`, `LSTLZZ`).
8. Java-Quellcode der reinen Module (`pap-codegen`, `tax-engine`, `payroll-core`) muss mit
   **Java 11 Sprachniveau kompilierbar** bleiben (keine Records, keine Switch-Expressions, kein `var` in
   Lambdas, keine Text-Blocks), damit er in der Agenten-Sandbox ohne Gradle geprüft werden kann.
   Ziel-Toolchain im Build ist trotzdem Java 21. `backend/` darf Java 21 nutzen.

## Build

```bash
gradle wrapper --gradle-version 8.14.3   # einmalig, erzeugt gradlew + gradle-wrapper.jar
./gradlew build                          # generiert PAP-Klassen und API-Interfaces, kompiliert, testet
./gradlew :backend:bootRun               # API auf http://localhost:8080 (Swagger UI: /swagger-ui.html)

cd frontend && npm ci && npm run dev     # generate:api läuft automatisch vorher
```

## Einschränkungen der KI-Sandbox (für Agenten)

* Kein Zugriff auf Maven Central / Gradle-Portal: Gradle-Build und Spring-Code können dort **nicht**
  ausgeführt werden. JDK 11 (`javac`, `java`) und Node 22 + npm sind verfügbar.
* Reine Java-Module mit `javac --release 11` prüfen; Tests über eine temporäre `main`-Klasse außerhalb
  des Repos ausführen, JUnit-Tests trotzdem im Repo schreiben.
* Repo-Pfad in der Shell: `/sessions/inspiring-gracious-cannonfada43/mnt/Steuernator3000`,
  für Datei-Tools: `/Users/hsvoss/Desktop/Daten/git/Steuernator3000`.
