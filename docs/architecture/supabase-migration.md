# Rechengrößen aus Supabase – Vorbereitung

Stand: 04.12.2026 · Bezug: [ADR 0003](adr/0003-rechengroessen-hinter-repository.md)

## Interface-Grenze

Die Fachlogik (`payroll-core`) kennt nur `de.steuernator.payroll.parameters.ParameterRepository`:

```java
SocialInsuranceParameters forMonth(YearMonth month);   // wirft ParametersNotFoundException
List<SocialInsuranceParameters> all();                 // chronologisch, lückenlos 01/2020–12/2027
```

Heute liefert `HardcodedParameterRepository` die Werte, im Backend als Bean in
`de.steuernator.api.config.CoreConfiguration#parameterRepository()`. Eine Supabase-Implementierung
(z. B. `SupabaseParameterRepository` im Modul `backend`, JDBC gegen Postgres oder PostgREST) ersetzt nur diese Bean.
`payroll-core` bleibt frei von Datenbank-Abhängigkeiten. Empfehlung: Werte beim Start vollständig laden und
unveränderlich im Speicher halten (96 Monate, 10 Datensätze); `forMonth` greift nie pro Request auf die DB zu.

Es ist **noch keine** Supabase-Abhängigkeit eingebaut.

## Tabellenentwurf `social_insurance_parameters`

Ein Datensatz = ein Gültigkeitszeitraum = ein `SocialInsuranceParameters`. Prozentsätze als `numeric` in Prozent
(nie `float`), Beträge als `bigint` Cent.

| Spalte | Typ | Feld in `SocialInsuranceParameters` |
|---|---|---|
| `id` | `text` PK | `id` (z. B. `P2022b`) |
| `valid_from` | `date` (1. des Monats) | `validFrom` |
| `valid_to` | `date` (1. des Monats, inklusiv) | `validTo` |
| `health_general_rate_percent` | `numeric(6,3)` | `healthGeneralRatePercent` |
| `health_reduced_rate_percent` | `numeric(6,3)` | `healthReducedRatePercent` |
| `health_average_additional_rate_percent` | `numeric(6,3)` | `healthAverageAdditionalRatePercent` |
| `contribution_ceiling_health_care_monthly_cents` | `bigint` | `contributionCeilingHealthCareMonthlyCents` |
| `compulsory_insurance_limit_yearly_cents` | `bigint` | `compulsoryInsuranceLimitYearlyCents` |
| `care_rate_percent` | `numeric(6,3)` | `careRatePercent` |
| `care_employee_rate_percent` | `numeric(6,3)` | `careEmployeeRatePercent` |
| `care_employer_rate_percent` | `numeric(6,3)` | `careEmployerRatePercent` |
| `care_employee_rate_saxony_percent` | `numeric(6,3)` | `careEmployeeRateSaxonyPercent` |
| `care_employer_rate_saxony_percent` | `numeric(6,3)` | `careEmployerRateSaxonyPercent` |
| `care_childless_surcharge_percent` | `numeric(6,3)` | `careChildlessSurchargePercent` |
| `care_child_discount_percent` | `numeric(6,3)` NULL | `careChildDiscountPercent` (NULL vor 07/2023) |
| `pension_rate_percent` | `numeric(6,3)` | `pensionRatePercent` |
| `unemployment_rate_percent` | `numeric(6,3)` | `unemploymentRatePercent` |
| `contribution_ceiling_pension_monthly_cents` | `bigint` | `contributionCeilingPensionMonthlyCents` (West bzw. einheitlich) |
| `contribution_ceiling_pension_east_monthly_cents` | `bigint` NULL | `contributionCeilingPensionEastMonthlyCents` (NULL ab 2025) |
| `minijob_limit_monthly_cents` | `bigint` | `minijobLimitMonthlyCents` |
| `transition_zone_upper_limit_monthly_cents` | `bigint` | `transitionZoneUpperLimitMonthlyCents` |
| `transition_factor_f` | `numeric(5,4)` | `transitionFactorF` |
| `transition_formula` | `text` CHECK (`A`,`B`) | `transitionFormula` |
| `minijob_flat_rate_health_percent` | `numeric(6,3)` | `minijobFlatRateHealthPercent` |
| `minijob_flat_rate_pension_percent` | `numeric(6,3)` | `minijobFlatRatePensionPercent` |
| `minijob_flat_rate_tax_percent` | `numeric(6,3)` | `minijobFlatRateTaxPercent` |
| `minijob_minimum_pension_base_cents` | `bigint` | `minijobMinimumPensionBaseCents` |
| `provisional_fields` | `text[]` NOT NULL DEFAULT `'{}'` | `provisionalFields` (Feldnamen wie im Java-Wertobjekt/API) |
| `source` | `text[]` NOT NULL | `sources` (mindestens ein Eintrag) |

Constraints: `valid_to >= valid_from`; keine Überlappung
(`EXCLUDE USING gist (daterange(valid_from, valid_to, '[]') WITH &&)`, Extension `btree_gist`);
`extract(day from valid_from) = 1`. Lesend per Row-Level-Security für die Rolle des Backends, Schreiben nur über
Migrationen (Review wie Code, Regel 3 in `CLAUDE.md`).

Abgeleitete Größen (Höchstzuschüsse PKV, AN-Anteil RV Minijob) werden **nicht** gespeichert, sondern im Wertobjekt
berechnet.

## Vertragstest (Idee)

`ParameterRepositoryContractTest` (abstrakte JUnit-Klasse in `payroll-core` Test-Fixtures), die jede
Implementierung erbt:

1. Für jeden Monat 01/2020–12/2027 liefert `forMonth` einen Satz, dessen `covers(month)` wahr ist; außerhalb
   `ParametersNotFoundException`.
2. `all()` ist chronologisch, lückenlos und überschneidungsfrei.
3. **Gleichheit mit der Referenz:** Für jeden Monat ist `supabase.forMonth(m).equals(hardcoded.forMonth(m))`
   (`SocialInsuranceParameters#equals` vergleicht Zahlen per `compareTo`, also unabhängig von der Skala).
4. Die Referenzfälle R1–R10 (`SocialInsuranceCalculatorTest`) laufen zusätzlich mit der neuen Implementierung.

Die Supabase-Variante läuft im CI gegen einen Postgres-Testcontainer, der mit denselben Migrationen befüllt wird.
Sobald Supabase die führende Quelle ist, wird die Richtung umgedreht (Hardcoded wird Test-Fixture).
