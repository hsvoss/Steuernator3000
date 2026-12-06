# Glossar – Fachbegriff ↔ Code-Bezeichner ↔ PAP-Variable

Code-Bezeichner: Englisch (Java/TypeScript); API-Felder wie in `api/openapi.yaml`. „–“ = keine Entsprechung.
Vorschläge (noch nicht in der Spec) sind mit *kursiv* markiert.

## Eingaben und Steuermerkmale

| Fachbegriff (Deutsch) | Erläuterung | Code / API | PAP |
|---|---|---|---|
| Abrechnungsjahr / -monat | Maßgeblich für den Rechtsstand | `year`, `month`, `YearMonth` | – (Wahl der PAP-Klasse) |
| Lohnzahlungszeitraum | Monat oder Jahr | `payPeriod` (`MONTHLY`/`YEARLY`) | `LZZ` (2/1) |
| Bruttoarbeitslohn | laufender Arbeitslohn ohne Sachbezug | `grossCents` | Teil von `RE4` |
| Geldwerter Vorteil / Sachbezug | z. B. Firmenwagen, erhöht Steuer- und SV-Brutto | `companyCarBenefitMonthlyCents` | Teil von `RE4` |
| Steuerpflichtiger Arbeitslohn | Brutto + Sachbezug | `taxableGrossCents` | `RE4` |
| Steuerklasse | I–VI | `taxClass` | `STKL` |
| Faktorverfahren / Faktor | nur Steuerklasse IV | `factor` | `af`, `f` |
| Zahl der Kinderfreibeträge | 0,5 je Elternteil und Kind | `childAllowanceFactor` | `ZKF` |
| Kirchensteuerpflicht / Religionsmerkmal | | `churchMember` | `R` |
| Bundesland | Kirchensteuersatz, Sachsen-PV, Rechtskreis | `federalState` | `PVS` (SN) / `KRV` (Ost) |
| Freibetrag (ELStAM) | Freibetrag für den LZZ bzw. Jahr | `annualTaxAllowanceCents` | `LZZFREIB` (laufender Lohn), `JFREIB` (nur sonstige Bezüge) |
| Hinzurechnungsbetrag | | – | `LZZHINZU`, `JHINZU` |
| Altersentlastungsbetrag | ab Vollendung 64. Lj. vor Jahresbeginn | `age` (*`birthYear`*) | `ALTER1`, `AJAHR` |
| Versorgungsbezüge | nicht in v1 | – | `VBEZ`, `VBEZM`, `VBEZS`, `VBS`, `VJAHR`, `JVBEZ`, `ZMVB` |
| Sonstige Bezüge / Einmalzahlung | nicht in v1 | – | `SONSTB`, `JRE4`, `STERBE`, `SONSTENT`, `JRE4ENT` |

## Steuern (Ausgaben)

| Fachbegriff | Code / API | PAP |
|---|---|---|
| Lohnsteuer | `incomeTaxCents` | `LSTLZZ` |
| Solidaritätszuschlag | `solidaritySurchargeCents` | `SOLZLZZ` |
| Bemessungsgrundlage der Kirchensteuer | `churchTaxBaseCents` | `BK` |
| Kirchensteuer (8 % BY/BW, 9 % sonst) | `churchTaxCents`, `churchTaxRatePercent` | – (aus `BK`) |
| Vorsorgepauschale | – (PAP-intern) | `VSP`, `VSPN`, `VSPKVPV`, `VSPR` |
| Programmablaufplan | `papVersion`, `PapRegistry` | PAP-Name, z. B. `Lohnsteuer2026` |
| Pauschsteuer Minijob (2 %) | *`flatRateTaxCents`* (AG-Kosten) | – |

## Sozialversicherung

| Fachbegriff | Erläuterung | Code / API | PAP |
|---|---|---|---|
| Gesamtsozialversicherungsbeitrag | KV+PV+RV+AV (AN+AG) | `SocialInsuranceBreakdown`, `EmployerCosts` | – |
| Krankenversicherung (GKV) | | `healthCents`, `HealthInsuranceType.STATUTORY` | `PKV = 0` |
| Freiwillig gesetzlich versichert | über JAEG, in GKV | `VOLUNTARY_STATUTORY` | `PKV = 0` |
| Private Krankenversicherung | | `PRIVATE` | `PKV = 1/2` (bis 2025), `PKV = 1` (2026) |
| Allgemeiner Beitragssatz KV | 14,6 % | `healthGeneralRatePercent` | im PAP `0,07` je Hälfte |
| Ermäßigter Beitragssatz KV | 14,0 %, ohne Krankengeld | *`healthReducedRatePercent`* | – |
| Kassenindividueller Zusatzbeitragssatz | voller Satz, paritätisch | `additionalContributionRatePercent` | `KVZ` |
| Durchschnittlicher Zusatzbeitragssatz | § 242a SGB V, BMG | `healthAverageAdditionalRatePercent` | (PAP: `KVSATZAG`-Konstante bis 2025) |
| Pflegeversicherung | | `careCents`, `careRatePercent` | – |
| Kinderlosenzuschlag | nur AN, ab 23, ohne Elterneigenschaft | `careChildlessSurchargePercent` | `PVZ` |
| Elterneigenschaft | § 55 Abs. 3a SGB XI | `parent` | (`PVZ = 0`) |
| Beitragsabschlag je Kind | 0,25 % für 2.–5. Kind < 25 (ab 07/2023) | `childrenUnder25`, *`careChildDiscountPercent`* | `PVA` |
| Besonderheit Sachsen | AN +0,5, AG −0,5 Punkte | `federalState = SN` | `PVS` |
| Rentenversicherung | | `pensionCents`, `pensionRatePercent` | `RVSATZAN` (intern) |
| Rentenversicherungspflicht | | `pensionInsured` | `KRV` |
| Rechtskreis Ost/West | BBG RV/AV bis 2024 | *`pensionLegalArea`* | `KRV` (0/1, bis 2024) |
| Arbeitslosenversicherung | | `unemploymentCents`, `unemploymentRatePercent` | `ALV` (2026), `AVSATZAN` (intern) |
| Beitragsbemessungsgrenze (BBG) | Höchstbetrag beitragspflichtiges Entgelt | `contributionCeilingHealthCareMonthlyCents`, `contributionCeilingPensionMonthlyCents`, `contributionCeilingPensionEastMonthlyCents` | `BBGKVPV`, `BBGRV`, `BBGRVALV` (intern) |
| Versicherungspflichtgrenze / JAEG | Grenze für PKV-Wechsel | *`compulsoryInsuranceLimitYearlyCents`* | – |
| Arbeitsentgelt (AE) | SV-pflichtiges Monatsentgelt | intern `socialInsuranceGrossCents` (= `taxableGrossCents` je Monat) | – |
| Beitragspflichtige Einnahme (BE) | Bemessungsgrundlage nach BBG/Übergangsbereich | `healthCareAssessmentBaseCents`, `pensionUnemploymentAssessmentBaseCents` | – |
| Arbeitnehmeranteil / Arbeitgeberanteil | | `employeeShare` / `employerShare`; API: `socialInsurance.*` / `employer.*` | – |
| Arbeitgeberzuschuss PKV | § 257 SGB V, § 61 SGB XI | `employerSubsidy` (Flag), *`employerSubsidyCents`* | `PKPVAGZ` (2026), `PKV = 2` (bis 2025) |
| PKV-Basisbeitrag (KV + Pflege-Pflicht) | Monatsbetrag | `privateMonthlyPremiumCents`, `privateMonthlyCarePremiumCents` | `PKPV` |
| Höchstzuschuss | Deckel des AG-Zuschusses | *`maxEmployerSubsidyHealthCents`*, *`maxEmployerSubsidyCareCents`* | – |

## Minijob / Übergangsbereich

| Fachbegriff | Erläuterung | Code / API | PAP |
|---|---|---|---|
| Geringfügig entlohnte Beschäftigung (Minijob) | AE ≤ G | `employmentType = MINIJOB` | – (kein PAP-Aufruf) |
| Geringfügigkeitsgrenze (G) | 450/520/538/556/603/633 € | `minijobLimitMonthlyCents` | – |
| Übergangsbereich (Midijob, früher Gleitzone) | G < AE ≤ OG | `employmentType = TRANSITION_ZONE` | – |
| Obergrenze Übergangsbereich (OG) | 1.300/1.600/2.000 € | `transitionZoneUpperLimitMonthlyCents` | – |
| Faktor F | § 20 Abs. 2a SGB IV, 4 Nachkommastellen | *`transitionFactorF`* | – |
| Gesamtsozialversicherungsbeitragssatz (GSV) | Summe am 1.1. | *`totalContributionRatePercent`* | – |
| BE für Gesamtbeitrag | § 20 Abs. 2a Satz 1 | intern `assessmentBaseTotal` | – |
| BE für AN-Anteil | § 20 Abs. 2a Satz 6 (ab 10/2022) | intern `assessmentBaseEmployee` | – |
| Pauschalbeitrag KV / RV (Minijob) | 13 % (ab 2027: 17,5 %) / 15 % | *`minijobFlatRateHealthPercent`*, *`minijobFlatRatePensionPercent`* | – |
| Mindestbeitragsbemessungsgrundlage | 175 € (RV Minijob) | *`minijobMinimumPensionBaseCents`* | – |
| Regulär beschäftigt | AE > OG | `employmentType = REGULAR` | – |

## Ergebnis / Darstellung

| Fachbegriff | Code / API |
|---|---|
| Gesetzliches Netto | `netCents` |
| Auszahlungsbetrag | `payoutCents` |
| Netto-Quote | Netto / Brutto in % (Frontend) |
| Sozialversicherung gesamt (AN) | `socialInsurance.totalCents` |
| Steuern gesamt | `taxes.totalCents` |
| Arbeitgeberkosten / Gesamtkosten | `employer.totalCostCents` |
| Faustformel-Linie | 0,53 × Brutto/Monat + 502 € (nur Grafik) |
