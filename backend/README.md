# backend – Spring Boot REST-API

Spring Boot 3.5 / Java 21. Implementiert die aus `api/openapi.yaml` generierten Interfaces (Contract First,
ADR 0001) und delegiert an `payroll-core` (Sozialversicherung, Kirchensteuer, Orchestrierung) und `tax-engine`
(Lohnsteuer aus dem BMF-PAP).

## Starten

```bash
./gradlew :backend:bootRun
# API:        http://localhost:8080/api/v1/...
# Swagger UI: http://localhost:8080/swagger-ui.html   (zeigt die statische Spec /openapi.yaml)
# Health:     http://localhost:8080/actuator/health
```

Beispiel:

```bash
curl -s localhost:8080/api/v1/calculations/net-salary -H 'Content-Type: application/json' -d '{
  "year": 2026, "month": 5, "payPeriod": "MONTHLY", "grossCents": 450000, "taxClass": 1,
  "federalState": "NW", "healthInsurance": {"type": "STATUTORY", "additionalContributionRatePercent": 2.9}}'
# → netCents 287109 (LSt 650,16 €, SV 978,75 €)
```

## Aufbau

| Paket | Inhalt |
|---|---|
| `de.steuernator.api.generated.*` | **generiert** (`openApiGenerate` → `build/generated/openapi`), nicht eingecheckt |
| `de.steuernator.api.web` | `CalculationController`, `MetadataController` (implementieren `CalculationApi`, `MetadataApi`), `ProblemDetailsAdvice` |
| `de.steuernator.api.mapping` | `NetSalaryMapper`, `MetadataMapper` – handgeschriebenes Mapping DTO ↔ Domäne |
| `de.steuernator.api.config` | Beans `LohnsteuerEngine`, `ParameterRepository` (Interface!), `NetSalaryCalculator`; CORS |

## Fehler (RFC 9457, `application/problem+json`)

| Status | `code` | Auslöser |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Bean Validation der generierten Modelle, unlesbares JSON/unbekannter Enum-Wert, fachliche Validierung (Faktor nur StKl IV, PV-Anteil der PKV-Prämie bei AG-Zuschuss, ZKF-Raster 0,5, > 1000 Kurvenpunkte …). Feldfehler in `errors: [{field, message}]`. |
| 422 | `PAP_NOT_AVAILABLE` | Kein PAP für den Monat (07/2023–12/2024, 2027) – auch bei Minijob, keine Teilergebnisse (ADR 0005 Nr. 1). |
| 404 | `NOT_FOUND` | Unbekannter Pfad, keine Rechengrößen für den Monat. |
| 500 | `INTERNAL_ERROR` | Unerwartet; ohne Details. |

## Konfiguration

| Property | Standard | Zweck |
|---|---|---|
| `server.port` | `8080` | |
| `steuernator.cors.allowed-origins` | `http://localhost:3000` | CORS für `/api/**` (Liste, z. B. per `STEUERNATOR_CORS_ALLOWED_ORIGINS`) |
| `springdoc.swagger-ui.url` | `/openapi.yaml` | Swagger UI nutzt die statische Spec (beim Build nach `classpath:/static` kopiert) |

## Datenschutz (NFA-07)

Keine Persistenz, keine Gehalts-/Personenwerte in Logs (`NetSalaryInput#toString` enthält keine Beträge).

## Tests

```bash
./gradlew :backend:test
```

* `NetSalaryMapperTest`, `MetadataMapperTest` – reine Unit-Tests des Mappings.
* `CalculationControllerTest` (`@WebMvcTest`) – Validierung (400), `PAP_NOT_AVAILABLE` (422), 404, CORS, Kurve.
* `SteuernatorApplicationSmokeTest` (`@SpringBootTest`) – Kontext, Actuator, statische Spec, ein Rechenaufruf.

## Rechengrößen und Supabase

Siehe `docs/architecture/supabase-migration.md`. Für eine Datenbank-Quelle wird nur die Bean
`ParameterRepository` in `CoreConfiguration` ersetzt.
