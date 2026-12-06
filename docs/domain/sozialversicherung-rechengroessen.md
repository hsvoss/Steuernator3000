# Sozialversicherung – Rechengrößen und Berechnungsregeln 2020–2027

> **Zweck:** Einzige fachliche Grundlage für `payroll-core` (`ParameterRepository`, `HardcodedParameterRepository`,
> `SocialInsuranceCalculator`). Alle Werte sind so aufbereitet, dass sie 1:1 in Code übernommen werden können.
> Stand der Recherche: **04.12.2026**. Autor: Requirements Engineering.
>
> Lohnsteuer/Soli/Kirchensteuer-Bemessungsgrundlage sind **nicht** Gegenstand dieses Dokuments (PAP, siehe
> `docs/domain/pap-eingabeparameter.md`).

## 0. Konventionen

* Beitragssätze in **Prozent** mit bis zu drei Nachkommastellen (z. B. `1.525`). Im Code als `BigDecimal` aus String
  (`new BigDecimal("1.525")`), nie aus `double`.
* Beträge in **Euro mit Cent** in diesem Dokument; im Code `long` Cent bzw. `BigDecimal` mit Skala 2.
* „AN“ = Arbeitnehmer/Beschäftigter, „AG“ = Arbeitgeber, „BE“ = beitragspflichtige Einnahme, „AE“ = Arbeitsentgelt
  (monatlich), „G“ = Geringfügigkeitsgrenze, „OG“ = Obergrenze des Übergangsbereichs, „ZB“ = Zusatzbeitragssatz.
* **Rundung „kaufmännisch“** = `RoundingMode.HALF_UP` auf 2 Nachkommastellen (§ 123 Abs. 1 SGB VI i. V. m. § 121 Abs. 2
  SGB VI; § 2 BVV).
* Status je Wert:
  * ✅ = gegen mindestens zwei unabhängige Quellen geprüft (häufig: Verordnung/Bekanntmachung **und** die im Repo liegenden
    offiziellen BMF-PAP-XML, die die SV-Werte für die Vorsorgepauschale fest einprogrammiert haben),
  * ☑️ = eine belastbare Quelle (amtlich oder Spitzenverband/Krankenkasse), plausibilisiert durch Herleitung,
  * ⚠️ = **vorläufig / nicht abschließend beschlossen** – im Code als `provisional = true` kennzeichnen und in der API-Antwort
    eine Warnung ausgeben.

## 1. Gültigkeitszeiträume (monatsgenau)

Ein Parametersatz gilt jeweils vom ersten bis zum letzten Monat (inklusive). `ParameterRepository.forMonth(YearMonth)` muss
für **jeden** Monat 01/2020–12/2027 genau einen Satz liefern.

| ID | gültig von | gültig bis | Auslöser des Wechsels |
|---|---|---|---|
| P2020 | 2020-01 | 2020-12 | SV-Rechengrößen 2020, ZB 1,1 % |
| P2021 | 2021-01 | 2021-12 | SV-Rechengrößen 2021, ZB 1,3 % |
| P2022a | 2022-01 | 2022-09 | SV-Rechengrößen 2022, PV-Kinderlosenzuschlag 0,35 % |
| P2022b | 2022-10 | 2022-12 | Minijob-Grenze 520 €, Übergangsbereich bis 1.600 €, neue Midijob-Formel, F = 0,7009 |
| P2023a | 2023-01 | 2023-06 | SV-Rechengrößen 2023, ZB 1,6 %, AV 2,6 %, Übergangsbereich bis 2.000 € |
| P2023b | 2023-07 | 2023-12 | PUEG: PV 3,4 %, Kinderlosenzuschlag 0,6 %, Abschläge ab 2. Kind |
| P2024 | 2024-01 | 2024-12 | SV-Rechengrößen 2024, ZB 1,7 %, Minijob 538 € |
| P2025 | 2025-01 | 2025-12 | Einheitliche RV-BBG (Ost/West aufgehoben), PV 3,6 %, ZB 2,5 %, Minijob 556 € |
| P2026 | 2026-01 | 2026-12 | SV-Rechengrößen 2026, ZB 2,9 %, Minijob 603 € |
| P2027 | 2027-01 | 2027-12 | SV-Rechengrößen 2027 (inkl. Sonderanhebung KV-BBG), Minijob 633 €, Minijob-KV-Pauschale 17,5 %, neuer Faktor F ⚠️ |

## 2. Krankenversicherung (GKV)

| Zeitraum | allg. Beitragssatz (§ 241 SGB V) | ermäßigt (§ 243) | Ø Zusatzbeitrag (§ 242a) | BBG KV/PV jährlich | BBG KV/PV monatlich | Versicherungspflichtgrenze (JAEG) jährlich | Status |
|---|---|---|---|---|---|---|---|
| P2020 | 14,6 % | 14,0 % | 1,1 % | 56.250,00 € | 4.687,50 € | 62.550 € | ✅ |
| P2021 | 14,6 % | 14,0 % | 1,3 % | 58.050,00 € | 4.837,50 € | 64.350 € | ✅ |
| P2022a/b | 14,6 % | 14,0 % | 1,3 % | 58.050,00 € | 4.837,50 € | 64.350 € | ✅ |
| P2023a/b | 14,6 % | 14,0 % | 1,6 % | 59.850,00 € | 4.987,50 € | 66.600 € | ✅ |
| P2024 | 14,6 % | 14,0 % | 1,7 % | 62.100,00 € | 5.175,00 € | 69.300 € | ✅ |
| P2025 | 14,6 % | 14,0 % | 2,5 % | 66.150,00 € | 5.512,50 € | 73.800 € | ✅ |
| P2026 | 14,6 % | 14,0 % | 2,9 % | 69.750,00 € | 5.812,50 € | 77.400 € | ✅ |
| P2027 | 14,6 % | 14,0 % | 2,9 % | 76.500,00 € | 6.375,00 € | 84.150 € | ✅ (BBG, JAEG: Bundesrat-Zustimmung 20.11.2026; ZB: BMG 30.10.2026) |

Hinweise:

* **Aufteilung KV (seit 01/2019 paritätisch):** AN-Satz = AG-Satz = (14,6 + ZB_kasse) / 2. Für die Beitragsberechnung gilt
  der **kassenindividuelle** ZB (`healthInsurance.additionalContributionRatePercent`); fehlt er, wird der Ø-ZB des Jahres
  verwendet. Der Ø-ZB wird außerdem für Faktor F (§ 20 Abs. 2a SGB IV), für den PKV-Höchstzuschuss (§ 257 SGB V) und ab
  2027 für die Minijob-KV-Pauschale (§ 249b SGB V n. F.) verwendet.
* Der ermäßigte Satz (kein Krankengeldanspruch) wird in v1 **nicht** verwendet; nur als Rechengröße genannt.
* Die JAEG wird nur zur **Plausibilisierung** (Warnung „PKV unter Versicherungspflichtgrenze“) gebraucht. JAEG 2020–2026:
  ☑️ (eine Quelle je Jahr, Werte aus den jeweiligen SV-Rechengrößenverordnungen; nicht rechenrelevant).
* 2027: Die KV-BBG enthält eine gesetzliche **Sonderanhebung um 300 €/Monat** (GKV-Beitragssatzstabilisierungsgesetz,
  in Kraft 30.07.2026) zusätzlich zur Lohndynamik.
* Zweitquelle BBG/ZB 2020–2026: Konstanten `BBGKVPV` und `KVSATZAG` (= ZB/2 + 7 %) in den PAP-XML unter
  `tax-engine/src/main/pap/` (2020: 56250 / 0,0055; 2021+2022: 58050 / 0,0065; 2023: 59850 / 0,008; 2025: 66150 / 0,0125;
  2026: 69750). 2024 und 2026-ZB: lohn-info.de, Bundesregierung (BBG 2024), BAnz AT 10.11.2025 B7 (ZB 2026).

## 3. Pflegeversicherung (soziale PV, §§ 55, 58 SGB XI)

### 3.1 Beitragssätze

| Zeitraum | Satz gesamt | AN-Anteil (Eltern, 1 Kind) | AG-Anteil | Kinderlosenzuschlag (nur AN) | Abschlag je Kind (2.–5. Kind < 25) | Sachsen AN | Sachsen AG | Status |
|---|---|---|---|---|---|---|---|---|
| P2020 | 3,05 % | 1,525 % | 1,525 % | 0,25 % | – | 2,025 % | 1,025 % | ✅ |
| P2021 | 3,05 % | 1,525 % | 1,525 % | 0,25 % | – | 2,025 % | 1,025 % | ✅ |
| P2022a/b | 3,05 % | 1,525 % | 1,525 % | 0,35 % | – | 2,025 % | 1,025 % | ✅ |
| P2023a | 3,05 % | 1,525 % | 1,525 % | 0,35 % | – | 2,025 % | 1,025 % | ✅ |
| P2023b | 3,40 % | 1,700 % | 1,700 % | 0,60 % | 0,25 % | 2,200 % | 1,200 % | ✅ |
| P2024 | 3,40 % | 1,700 % | 1,700 % | 0,60 % | 0,25 % | 2,200 % | 1,200 % | ✅ |
| P2025 | 3,60 % | 1,800 % | 1,800 % | 0,60 % | 0,25 % | 2,300 % | 1,300 % | ✅ |
| P2026 | 3,60 % | 1,800 % | 1,800 % | 0,60 % | 0,25 % | 2,300 % | 1,300 % | ✅ |
| P2027 | 3,60 % | 1,800 % | 1,800 % | **0,60 % (geltendes Recht) – geplant 0,90 %** | 0,25 % | 2,300 % | 1,300 % | ⚠️ Zuschlag |

**2027 / Kinderlosenzuschlag ⚠️:** Der Regierungsentwurf des Pflegeneuordnungsgesetzes (PNOG, Kabinett 30.09.2026,
1. Lesung Bundestag 05.11.2026, BT-Drs. 21/8869) sieht eine Anhebung des Zuschlags von 0,6 auf 0,9 Beitragssatzpunkte ab
01.01.2027 vor. Bis zur Verkündung gilt geltendes Recht (0,6). Umsetzung: Wert `0.6` mit `provisional = true`; Wechsel auf
`0.9` erst nach Verkündung im BGBl. Der allgemeine Satz 3,6 % bleibt nach allen Quellen unverändert. Der im PNOG ebenfalls
geplante AG-Pflegebeitrag für Minijobs (3,6 %) soll erst **2028** gelten – für dieses Projekt irrelevant.

Zweitquelle 2020–2026: PAP-Konstanten `PVSATZAN`/`PVSATZAG` (Sachsen 0,02025/0,01025, sonst 0,01525; Zuschlag 0,0025 in
2020/2021, 0,0035 ab 2022; 2025/2026: 0,023/0,018, Zuschlag 0,006, Abschlag `PVA × 0,0025`).

### 3.2 Regeln

**AN-Beitragssatz PV** (regulär, ohne Übergangsbereich):

```
basis   = sachsen ? satzANSachsen : satzAN           (Tabelle oben)
zuschlag = kinderlosenzuschlagPflichtig ? kinderlosenzuschlag : 0
abschlag = (ab 2023-07 und Elterneigenschaft) ? 0,25 × min(max(kinderUnter25 − 1, 0), 4) : 0
satzAN  = basis + zuschlag − abschlag
satzAG  = sachsen ? satzAGSachsen : satzAG
```

* **Kinderlosenzuschlag** (§ 55 Abs. 3 SGB XI): fällig, wenn **keine Elterneigenschaft** (§ 55 Abs. 3a SGB XI; leibliche,
  Adoptiv-, Stief-, Pflegekinder – Alter des Kindes egal) **und** das 23. Lebensjahr vollendet ist (Zuschlag ab dem Monat
  **nach** dem Monat der Vollendung des 23. Lebensjahres) **und** Geburt **nach dem 31.12.1939**. Weitere Ausnahmen
  (Wehr-/Zivildienstleistende, Bürgergeld-Bezieher) sind in v1 nicht abgebildet.
* **Abschläge** (§ 55 Abs. 3 Satz 4 ff. SGB XI, seit 01.07.2023): 0,25 Beitragssatzpunkte für das 2. bis 5. Kind, **nur
  für Kinder unter 25 Jahren**; das 1. Kind unter 25 löst keinen Abschlag aus. Maßgeblich ist die **Zahl der Kinder unter 25**
  (ist das älteste Kind 25 oder älter, zählt es nicht mehr mit; das nächstjüngere wird zum „ersten Kind unter 25“).
  Der Abschlag endet mit Ablauf des Monats, in dem das jeweilige Kind 25 wird. Höchstabschlag 1,0 Punkte.
  Daraus: `anzahlAbschlaege = min(max(childrenUnder25 − 1, 0), 4)` (= PAP-Eingabe `PVA`).
  Quellen: DRV-FAQ Beitragsstaffelung PV; TK Firmenkunden „Bis zu welchem Alter der Kinder gelten Abschläge“.
* Zuschlag und Abschlag schließen sich aus (Abschlag setzt Elterneigenschaft voraus).
* Der Zuschlag/Abschlag betrifft **nur den AN-Anteil**; der AG-Anteil bleibt unverändert.
* **Sachsen** (§ 58 Abs. 3 SGB XI): AN trägt 0,5 Punkte mehr, AG 0,5 Punkte weniger. Maßgeblich ist der
  **Beschäftigungsort** in Sachsen (in der API vereinfacht: `federalState == SN`).
* **Altersgrenze Kinderlosenzuschlag** für die API-Eingabe `age`: Zuschlag, wenn `age >= 23` (exakt: ab dem Folgemonat des
  23. Geburtstags – mit `age` allein nicht monatsgenau bestimmbar, siehe offene Punkte). Geburtsjahrgänge vor 1940: ohne
  Geburtsjahr nur näherungsweise über `year − age < 1940` bestimmbar.

## 4. Rentenversicherung (RV) und Arbeitslosenversicherung (AV)

| Zeitraum | RV-Satz (AN/AG je) | AV-Satz (AN/AG je) | BBG RV/AV West jährlich | West monatlich | BBG RV/AV Ost jährlich | Ost monatlich | Status |
|---|---|---|---|---|---|---|---|
| P2020 | 18,6 % (9,3) | 2,4 % (1,2) | 82.800 € | 6.900,00 € | 77.400 € | 6.450,00 € | ✅ |
| P2021 | 18,6 % (9,3) | 2,4 % (1,2) | 85.200 € | 7.100,00 € | 80.400 € | 6.700,00 € | ✅ |
| P2022a/b | 18,6 % (9,3) | 2,4 % (1,2) | 84.600 € | 7.050,00 € | 81.000 € | 6.750,00 € | ✅ |
| P2023a/b | 18,6 % (9,3) | 2,6 % (1,3) | 87.600 € | 7.300,00 € | 85.200 € | 7.100,00 € | ✅ |
| P2024 | 18,6 % (9,3) | 2,6 % (1,3) | 90.600 € | 7.550,00 € | 89.400 € | 7.450,00 € | ✅ |
| P2025 | 18,6 % (9,3) | 2,6 % (1,3) | 96.600 € (bundeseinheitlich) | 8.050,00 € | – | – | ✅ |
| P2026 | 18,6 % (9,3) | 2,6 % (1,3) | 101.400 € (bundeseinheitlich) | 8.450,00 € | – | – | ✅ |
| P2027 | 18,6 % (9,3) ⚠️ | 2,6 % (1,3) | 106.200 € (bundeseinheitlich) | 8.850,00 € | – | – | BBG ✅, RV-Satz ⚠️ |

Hinweise:

* **AV:** 2,4 % in 2020–2022 (befristete Absenkung per Beitragssatzverordnung 2019), ab 01.01.2023 2,6 % (§ 341 Abs. 2 SGB III).
  Zweitquelle 2026: PAP-Konstante `AVSATZAN = 0,013`.
* **RV-Satz 2027 ⚠️:** Der Rentenversicherungsbericht 2026 (Kabinett 18.11.2026) weist für 2027 unverändert 18,6 % aus;
  die förmliche Bekanntmachung/Verordnung für 2027 wurde bis 04.12.2026 nicht gefunden. Wert `18.6` mit `provisional = true`.
* **Ost/West** (bis 12/2024): Maßgeblich ist der **Rechtskreis des Beschäftigungsortes**. Ost = BB, MV, SN, ST, TH und der
  **Ostteil Berlins**; West = übrige Länder und Berlin-West. Mit `federalState = BE` ist der Rechtskreis nicht bestimmbar
  (siehe Spec-Änderungsvorschläge). Ab 01/2025 gibt es nur noch eine BBG.
* Die AV verwendet dieselbe BBG wie die RV (West/Ost bzw. einheitlich).
* **Knappschaftliche RV** (nur genannt, nicht implementiert): Beitragssatz 24,7 % (AN 9,3 %, AG 15,4 %); BBG z. B. 2023
  West 8.950 €/Ost 8.700 €/Monat, 2024 West 9.300 €/Ost 9.200 €/Monat (Bundesregierung), 2027 10.900 €/Monat bzw.
  130.800 €/Jahr. Übrige Jahre nicht verifiziert, weil nicht benötigt.
* Zweitquelle BBG 2020–2023, 2025, 2026: PAP-Konstanten `BBGRV`/`BBGRVALV` (82800/77400, 85200/80400, 84600/81000,
  87600/85200, 96600, 101400).

## 5. Geringfügigkeitsgrenze (Minijob) und Übergangsbereich (Midijob)

### 5.1 Grenzen und Faktor F

| Zeitraum | Geringfügigkeitsgrenze G (§ 8 SGB IV) | Übergangsbereich (§ 20 Abs. 2 SGB IV) | OG | Zähler F | Gesamt-SV-Satz (GSV) | Faktor F | Formel-Fassung | Status |
|---|---|---|---|---|---|---|---|---|
| P2020 | 450 € | 450,01 – 1.300,00 € | 1.300 | 30 % | 39,75 % | **0,7547** | A (bis 09/2022) | ✅ |
| P2021 | 450 € | 450,01 – 1.300,00 € | 1.300 | 30 % | 39,95 % | **0,7509** | A | ✅ |
| P2022a | 450 € | 450,01 – 1.300,00 € | 1.300 | 30 % | 39,95 % | **0,7509** | A | ✅ |
| P2022b | 520 € | 520,01 – 1.600,00 € | 1.600 | 28 % | 39,95 % | **0,7009** (gesetzlich festgelegt, § 20 Abs. 2a S. 3 SGB IV) | B (ab 10/2022) | ✅ |
| P2023a/b | 520 € | 520,01 – 2.000,00 € | 2.000 | 28 % | 40,45 % | **0,6922** | B | ✅ |
| P2024 | 538 € | 538,01 – 2.000,00 € | 2.000 | 28 % | 40,90 % | **0,6846** | B | ✅ |
| P2025 | 556 € | 556,01 – 2.000,00 € | 2.000 | 28 % | 41,90 % | **0,6683** | B | ✅ |
| P2026 | 603 € | 603,01 – 2.000,00 € | 2.000 | 28 % | 42,30 % | **0,6619** | B | ✅ |
| P2027 | 633 € | 633,01 – 2.000,00 € | 2.000 | **32,5 %** (14,6 + Ø-ZB 2,9 + 15) | 42,30 % ⚠️ | **0,7683** ⚠️ | B | G ✅ (abgeleitet), F ⚠️ |

**Herleitung/Regeln:**

* **G ab 10/2022 dynamisch** (§ 8 Abs. 1a SGB IV): `G = Mindestlohn × 130 / 3`, auf volle Euro **aufgerundet**.
  10/2022: 12,00 → 520; 2024: 12,41 → 537,77 → 538; 2025: 12,82 → 555,53 → 556; 2026: 13,90 → 602,33 → 603;
  **2027: 14,60 € (Fünfte Mindestlohnanpassungsverordnung) → 632,67 → 633 €**. Die BMAS-Bekanntmachung der Grenze 2027 im
  BAnz habe ich nicht direkt eingesehen; 633 € wird übereinstimmend von Minijob-Zentrale, AOK, lohn-info und Lexware genannt.
* **GSV** = Summe der **am 1. Januar** des Kalenderjahres geltenden Sätze RV + PV (ohne Kinderlosenzuschlag) + AV +
  (14,6 % + Ø-ZB). Deshalb bleibt F 2023 trotz PV-Erhöhung zum 01.07.2023 bei 0,6922.
* **F = Zähler / GSV, gerundet auf 4 Nachkommastellen** (kaufmännisch; vom BMAS bis 31.12. für das Folgejahr im BAnz
  bekanntgegeben). Zähler: bis 09/2022 30 % (KV-Pauschale 13 + RV-Pauschale 15 + Pauschsteuer 2), 10/2022–12/2026 28 %
  (13 + 15). Kontrolle: 30/39,75 = 0,75471…; 28/42,3 = 0,66194… → 0,6619.
* **F 2027 ⚠️:** Das GKV-Beitragssatzstabilisierungsgesetz (BGBl. verkündet 29.07.2026, in Kraft 30.07.2026) ändert
  § 249b SGB V (Minijob-KV-Pauschale = allg. Satz + Ø-ZB) und § 20 Abs. 2a SGB IV: Zähler ist ab 2027
  „allgemeiner Beitragssatz + durchschnittlicher Zusatzbeitragssatz + RV-Pauschalbeitrag“ = 14,6 + 2,9 + 15 = 32,5 %.
  Mit GSV 2027 = 18,6 + 3,6 + 2,6 + 14,6 + 2,9 = 42,3 % ergibt sich **F = 0,7683**. Die amtliche Bekanntmachung (BAnz,
  Frist 31.12.2026) lag am 04.12.2026 noch nicht vor; GSV hängt zusätzlich am RV-Satz 2027 (⚠️). Der genaue Gesetzeswortlaut
  der Neufassung wurde **nicht** eingesehen (nur Sekundärquellen: lohn-info.de, Büttner & Kollegen, Minijob-Zentrale).
* Der Kinderlosenzuschlag gehört **nicht** in den GSV; eine Anhebung auf 0,9 % (PNOG) ändert F daher nicht.

### 5.2 Klassifikation der Beschäftigung (je Monat)

```
AE = Monatsbrutto inkl. geldwertem Vorteil (SV-pflichtiges Arbeitsentgelt)
wenn AE <= G                → MINIJOB           (geringfügig entlohnt, § 8 Abs. 1 Nr. 1 SGB IV)
sonst wenn AE <= OG         → TRANSITION_ZONE   (Übergangsbereich, § 20 Abs. 2 SGB IV)
sonst                       → REGULAR
```

Vereinfachungen v1 (in `offene-punkte.md` dokumentiert): eine einzige Beschäftigung; „regelmäßiges“ Entgelt = eingegebenes
Monatsentgelt; keine Azubis (für Auszubildende gilt der Übergangsbereich nicht, § 20 Abs. 2a letzter Satz SGB IV);
keine Bestandsschutzfälle (§ 134 SGB IV / § 2 Abs. 3 BVV); kurzfristige Beschäftigung nicht abgebildet.

### 5.3 Formeln Übergangsbereich – Fassung A (07/2019 – 09/2022)

Rechtsgrundlage: § 20 Abs. 2a SGB IV i. d. F. RV-Leistungsverbesserungs- und -Stabilisierungsgesetz (G = 450, OG = 1.300);
Beitragsaufteilung § 2 Abs. 2 BVV i. d. F. ab 01.07.2019 (Wortlaut: buzer.de, Fassung § 2 BVV ab 01.07.2019).

**(a) Beitragspflichtige Einnahme (für den Gesamtbeitrag):**

```
BE = F × 450 + ( 1300 / (1300 − 450) − 450 / (1300 − 450) × F ) × (AE − 450)
   = F × 450 + ( 1300/850 − 450/850 × F ) × (AE − 450)
```

**(b) Arbeitnehmeranteil:** In Fassung A gibt es **keine** eigene AN-Bemessungsgrundlage. Der AG trägt seinen
**regulären halben Beitrag auf das tatsächliche AE**, der AN den Rest:

```
Gesamtbeitrag_zweig = 2 × round2( BE × satzGesamt_zweig / 2 )        (§ 2 Abs. 2 S. 1 BVV a. F.)
AG_zweig            = round2( AE × satzAG_zweig )                    (§ 2 Abs. 2 S. 2 BVV a. F.)
AN_zweig            = Gesamtbeitrag_zweig − AG_zweig                 (§ 2 Abs. 2 S. 3 BVV a. F.)
PV-Kinderlosenzuschlag (nur AN) = round2( BE × zuschlag )            (§ 2 Abs. 2 S. 5 BVV a. F.) → zum AN-Anteil addieren
```

* `satzGesamt`: KV = 14,6 + ZB_kasse; PV = 3,05; RV = 18,6; AV = 2,4.
* `satzAG`: KV = (14,6 + ZB_kasse)/2; PV = 1,525 bzw. **Sachsen 1,025**; RV = 9,3; AV = 1,2.
* Vereinfachte Formeln (unrundete Koeffizienten, zur Testkontrolle):
  2020 (F 0,7547): `BE = 1,1298647059 × AE − 168,8241176471`;
  2021/2022a (F 0,7509): `BE = 1,1318764706 × AE − 171,4394117647`.

### 5.4 Formeln Übergangsbereich – Fassung B (ab 10/2022)

Rechtsgrundlage: § 20 Abs. 2a SGB IV i. d. F. Gesetz zur Erhöhung des Schutzes durch den gesetzlichen Mindestlohn
(BGBl. I 2022 S. 969) und Anhebung der OG auf 2.000 € zum 01.01.2023; § 2 Abs. 2 BVV (aktueller Wortlaut,
gesetze-im-internet.de/beitrvv/__2.html).

**(a) Beitragspflichtige Einnahme für den Gesamtbeitrag (§ 20 Abs. 2a Satz 1 SGB IV):**

```
BE_gesamt = F × G + ( OG / (OG − G) − G / (OG − G) × F ) × (AE − G)
```

**(b) Beitragspflichtige Einnahme für den AN-Anteil (§ 20 Abs. 2a Satz 6 SGB IV):**

```
BE_AN = OG / (OG − G) × (AE − G)
```

**Aufteilung je Versicherungszweig (§ 2 Abs. 2 BVV):**

```
Gesamtbeitrag_zweig = 2 × round2( BE_gesamt × satzGesamt_zweig / 2 )     (Satz 1)
AN_zweig            = round2( BE_AN × satzAN_zweig )                     (Satz 3; KV: (14,6+ZB_kasse)/2; PV: 1,8 bzw. Sachsen 2,3 …)
AG_zweig            = Gesamtbeitrag_zweig − AN_zweig                     (Satz 4)

PV-Kinderlosenzuschlag (nur AN) = round2( BE_gesamt × zuschlag )         (Satz 6) → zu AN_PV und zu Gesamtbeitrag_PV addieren
PV-Abschläge (nur AN, ab 07/2023) = round2( BE_AN × 0,25 % × anzahlAbschlaege )   (Satz 7) → von AN_PV abziehen,
                                                                                    Gesamtbeitrag_PV = AG_PV + AN_PV
```

* Der AG-Anteil PV bleibt bei Zuschlag und Abschlägen **unverändert** (= Gesamtbeitrag ohne Zuschlag/Abschlag − AN-Anteil
  ohne Zuschlag/Abschlag).
* Sachsen: `satzAN_PV` = AN-Satz Sachsen (2,025 / 2,2 / 2,3 %), Gesamtbeitrag unverändert, AG = Rest.
* Satz 5 BVV (Entgelte bis zur Geringfügigkeitsgrenze in Fällen des § 20 Abs. 2a, z. B. Mehrfachbeschäftigung) ist in v1
  nicht relevant.
* **Rundung der BE:** BE_gesamt und BE_AN sind Geldbeträge → auf 2 Nachkommastellen kaufmännisch runden (§ 20 Abs. 2a
  vorletzter Satz SGB IV verweist auf §§ 121, 123 SGB VI). Zwischenergebnisse (Quotienten, Klammerausdruck) werden **nicht**
  gerundet (vgl. vereinfachte Formeln der DRV/Krankenkassen mit 10 Nachkommastellen). Implementierung: `BigDecimal` mit
  `MathContext` ≥ 20 Stellen, erst BE auf Skala 2 `HALF_UP`.
* Faktor F ist bereits auf 4 Nachkommastellen gerundet (Tabelle 5.1) und wird als solcher verwendet.

**Vereinfachte Formeln (unrundete Koeffizienten, nur zur Testkontrolle):**

| Zeitraum | BE_gesamt | BE_AN |
|---|---|---|
| P2022b | 1,1440111111 × AE − 230,4177777778 | 1,4814814815 × AE − 770,3703703704 |
| P2023a/b | 1,1081459459 × AE − 216,2918918919 | 1,3513513514 × AE − 702,7027027027 |
| P2024 | 1,1160637483 × AE − 232,1274965800 | 1,3679890561 × AE − 735,9781121751 |
| P2025 | 1,1277182825 × AE − 255,4365650970 | 1,3850415512 × AE − 770,0831024931 |
| P2026 | 1,1459372226 × AE − 291,8744452398 | 1,4316392269 × AE − 863,2784538296 |
| P2027 ⚠️ (F 0,7683) | 1,1072904901 × AE − 214,5809802487 | 1,4630577908 × AE − 926,1155815655 |

Die 2026er Koeffizienten stimmen mit DRV-Lexikon „Übergangsbereich“ und DAK (1,1459372 / 291,8744452; 1,4316392 /
863,2784538) überein.

## 6. Minijob (geringfügig entlohnte Beschäftigung, gewerblich)

| Zeitraum | AG-Pauschale KV (§ 249b SGB V) | AG-Pauschale RV (§ 172 Abs. 3 SGB VI) | RV-Eigenanteil AN | Pauschsteuer AG (§ 40a Abs. 2 EStG) | Status |
|---|---|---|---|---|---|
| P2020 – P2026 | 13 % | 15 % | 18,6 − 15 = **3,6 %** | 2 % | ✅ |
| P2027 | **17,5 %** (= 14,6 + Ø-ZB 2,9; dynamisch) | 15 % | 3,6 % ⚠️ (folgt RV-Satz) | **2 % (geltendes Recht) – geplant 5 %** | KV ✅, Steuer ⚠️ |

Regeln:

* KV-Pauschale nur, wenn der Minijobber **gesetzlich** krankenversichert ist (Pflicht, freiwillig oder familienversichert).
  Bei PKV: 0. Keine PV-, keine AV-Beiträge (AG-PV-Pauschale erst ab 2028 geplant).
* RV: Minijobber sind seit 2013 rentenversicherungspflichtig; Befreiung auf Antrag möglich (§ 6 Abs. 1b SGB VI) – in der API
  über `pensionInsured = false` abbildbar: dann AN-Anteil 0, AG zahlt weiter 15 %.
* **Rundung RV (§ 2 Abs. 1 Satz 3/5 BVV, nicht hälftig getragen):**
  ```
  bemessung   = max(AE, 175,00)                 (Mindestbeitragsbemessungsgrundlage § 163 Abs. 8 SGB VI)
  RV_gesamt   = round2( bemessung × 18,6 % )
  RV_AG       = round2( AE × 15 % )
  RV_AN       = RV_gesamt − RV_AG
  ```
  Die 175-€-Mindestgrundlage gilt nur bei RV-Pflicht (nicht bei Befreiung).
* Pauschsteuer 2 % deckt Lohnsteuer, Soli und Kirchensteuer ab und wird vom AG getragen (Annahme v1: AG wählt Pauschsteuer;
  AN-Steuer = 0, kein PAP-Aufruf). Ausweis nur in den Arbeitgeberkosten.
* **2027 Pauschsteuer ⚠️:** Einkommensteuerreformgesetz 2027 (Regierungsentwurf, BT-Drs. 21/8235) sieht 5 % vor;
  am 04.12.2026 nicht verabschiedet.
* Umlagen U1/U2/U3 und Unfallversicherung: außerhalb des Scopes (siehe API `EmployerCosts`).

## 7. Arbeitgeberzuschuss zur privaten Kranken- und Pflegeversicherung

Rechtsgrundlage: § 257 Abs. 2 SGB V (KV), § 61 Abs. 2 SGB XI (PV). Freiwillig gesetzlich Versicherte: § 257 Abs. 1 SGB V –
Zuschuss in Höhe des AG-Anteils, der bei Versicherungspflicht zu zahlen wäre (wirkt wie Pflichtversicherung).

**Berechnung (PKV):**

```
bemessung      = min(AE, BBG_KV_monat)
hoechstKV      = round2( bemessung × (14,6 + ØZB) / 2 / 100 )        (allg. Satz + Ø-ZB, je hälftig)
hoechstPV      = round2( bemessung × satzAG_PV / 100 )               (Sachsen: AG-Satz Sachsen)
zuschussKV     = min( praemieKV / 2, hoechstKV )                     (höchstens die Hälfte des tatsächlichen Beitrags)
zuschussPV     = min( praemiePV / 2, hoechstPV )
```

Monatliche **Höchstzuschüsse** bei AE ≥ BBG (Kontrollwerte):

| Zeitraum | KV-Höchstzuschuss | PV-Höchstzuschuss | PV Sachsen | Summe (ohne SN) | Summe Sachsen | Status |
|---|---|---|---|---|---|---|
| P2020 | 367,97 € | 71,48 € | 48,05 € | 439,45 € | 416,02 € | ☑️ berechnet |
| P2021 | 384,58 € | 73,77 € | 49,58 € | 458,35 € | 434,16 € | ☑️ berechnet |
| P2022a/b | 384,58 € | 73,77 € | 49,58 € | 458,35 € | 434,16 € | ☑️ berechnet |
| P2023a | 403,99 € | 76,06 € | 51,12 € | 480,05 € | 455,11 € | ☑️ berechnet |
| P2023b | 403,99 € | 84,79 € | 59,85 € | 488,78 € | 463,84 € | ☑️ berechnet |
| P2024 | 421,76 € | 87,98 € | 62,10 € | 509,74 € | 483,86 € | ☑️ berechnet |
| P2025 | 471,32 € | 99,23 € | 71,66 € | 570,55 € | 542,98 € | ✅ (KV 471,32 bei TK/Verivox) |
| P2026 | 508,59 € | 104,63 € | 75,56 € | 613,22 € | 584,15 € | ✅ (TK, Barmer, PKV-Verband) |
| P2027 | 557,81 € | 114,75 € | 82,88 € | 672,56 € | 640,69 € | ☑️ berechnet (BBG und ZB 2027 beschlossen) |

* Der PV-Höchstzuschuss richtet sich nach dem **AG-Satz** (Kinderlosenzuschlag/Abschläge spielen keine Rolle).
* Kein Zuschuss für Wahlleistungen (nur substitutive KV); in v1 wird die eingegebene Prämie vollständig als zuschussfähig
  behandelt (Vereinfachung, siehe offene Punkte).
* Fehlt `privateMonthlyCarePremiumCents`, ist eine exakte getrennte Deckelung nicht möglich → siehe Spec-Vorschläge.
  Übergangsregel v1: `zuschuss = min(praemieGesamt / 2, hoechstKV + hoechstPV)` und Warnung.
* Die Hälfte der Prämie: `praemie / 2` auf Cent kaufmännisch runden.
* **Ausweis:** AN-Abzug „PKV (Eigenanteil)“ = Prämie gesamt − Zuschuss gesamt (KV und PV getrennt ausweisbar).
  Der Zuschuss ist steuerfrei (§ 3 Nr. 62 EStG) und geht in die PAP-Eingaben ein (siehe PAP-Dokument).

## 8. Rundungs- und Aufteilungsregeln – regulärer Fall (AE > OG)

Rechtsgrundlage: § 2 Abs. 1 BVV (Wortlaut gesetze-im-internet.de/beitrvv/__2.html); § 1 Abs. 2 BVV (Rechengänge ohne
Rundung von Zwischenergebnissen).

1. **Je Versicherungszweig getrennt** (KV inkl. Zusatzbeitrag, PV, RV, AV). Keine Rundung von Zwischenergebnissen.
2. `BE_zweig = min(AE, BBG_zweig_monat)` (KV/PV: BBG KV; RV/AV: BBG RV des Rechtskreises).
3. **Hälftig getragene Beiträge** (KV, RV, AV; PV nur wenn AN-Satz = AG-Satz):
   `AN = AG = round2(BE × satz / 2)`, `Gesamt = 2 × AN` („halber Satz, runden, verdoppeln“).
4. **Nicht hälftig getragene Beiträge** (PV mit Zuschlag, Abschlägen oder Sachsen):
   `AN = round2(BE × satzAN_inkl_Zuschlag_Abschlag)`, `AG = round2(BE × satzAG)`, `Gesamt = AN + AG`
   (§ 2 Abs. 1 Satz 3 und 4 BVV: Summe der getrennt gerundeten Anteile; vom Beschäftigten allein zu tragende Anteile
   „gegebenenfalls unter Berücksichtigung eines Beitragszuschlags oder von Beitragsabschlägen“ – also **ein** Satz für den
   AN-Anteil inkl. Zuschlag/Abschlag, **eine** Rundung).
5. KV-Satz AN = `(14,6 + ZB_kasse) / 2` als **ein** Satz (z. B. 8,75 %), eine Rundung.
6. Kaufmännisch runden (HALF_UP) auf Cent.
7. Nicht versichert (`pensionInsured = false` / `unemploymentInsured = false`): AN-Anteil 0; AG-Anteil in v1 ebenfalls 0
   (Sonderfälle wie AG-Anteil bei Altersvollrentnern § 172 Abs. 1 SGB VI / § 346 Abs. 3 SGB III nicht abgebildet).
8. PKV: KV- und PV-Beitrag entfallen; stattdessen Abschnitt 7.

**Jahresbetrachtung (`payPeriod = YEARLY`):** SV-Beiträge sind Monatsgrößen. Festlegung v1: `AE_monat = round2(Jahresbrutto / 12)`,
Berechnung für den gewählten Monat (Rechtsstand dieses Monats), Ergebnis × 12. (Abweichung zu einer echten Monat-für-Monat-
Rechnung über Rechtsänderungen hinweg ist bekannt; siehe offene Punkte.)

## 9. Algorithmus `SocialInsuranceCalculator` (Pseudocode, ein Monat)

```
p   = repo.forMonth(yearMonth)
AE  = grossMonthly + companyCarBenefitMonthly
typ = classify(AE, p.G, p.OG)

switch typ:
  MINIJOB:
     AN: RV_AN (Abschnitt 6), KV=PV=AV=0
     AG: KV_pausch (nur GKV), RV_AG, Pauschsteuer (separat ausweisen)
  TRANSITION_ZONE:
     if yearMonth <= 2022-09: Fassung A (5.3) else Fassung B (5.4)
     (gilt für KV/PV nur bei GKV; bei PKV: KV/PV via Abschnitt 7, RV/AV nach Übergangsbereich)
  REGULAR:
     Abschnitt 8

PV-Satz: Abschnitt 3.2 (sachsen = federalState == SN; zuschlag/abschläge aus parent, childrenUnder25, age)
KV-Satz: 14,6 + (ZB_kasse ?: ØZB)
RV-BBG: (yearMonth < 2025-01) ? (ost ? BBG_Ost : BBG_West) : BBG
```

Ausgabe je Zweig: AN-Anteil, AG-Anteil (Cent), angewandte Sätze, BE (KV/PV und RV/AV) und `employmentType`.

## 10. Referenzbeispiele (für Unit-Tests)

| # | Monat | Eingabe | Erwartung | Quelle |
|---|---|---|---|---|
| R1 | 05/2026 | AE 1.000,00 €, ZB 3,0 %, 1 Kind, nicht SN | BE_gesamt 854,06; BE_AN 568,36. KV gesamt 150,32 / AN 50,02 / AG 100,30; PV 30,74 / 10,23 / 20,51; RV 158,86 / 52,86 / 106,00; AV 22,20 / 7,39 / 14,81; Summe AN 120,50 | lohn-info.de (Beispiel 2026), nachgerechnet |
| R2 | 05/2026 | wie R1, aber kinderlos (Alter ≥ 23) | Zuschlag round2(854,06 × 0,6 %) = 5,12; PV AN 15,35, AG 20,51, gesamt 35,86 | lohn-info.de |
| R3 | 05/2026 | wie R1, aber Sachsen | PV gesamt 30,74; AN 13,07 (568,36 × 2,3 %); AG 17,67 | lohn-info.de |
| R4 | 05/2026 | wie R1, 3 Kinder < 25 | Abschlag-Variante BVV § 2 Abs. 2 S. 7: 10,23 − round2(568,36 × 0,5 %) = 10,23 − 2,84 = 7,39; AG 20,51 | lohn-info.de (7,39 €) |
| R5 | 06/2021 | AE 1.000,00 €, ZB 1,3 %, kinderlos, nicht SN (Fassung A) | BE 960,44; KV gesamt 152,70 / AG 79,50 / AN 73,20; PV 29,30 / 15,25 / 14,05 + Zuschlag 2,40 → AN 16,45; RV 178,64 / 93,00 / 85,64; AV 23,06 / 12,00 / 11,06 | eigene Berechnung nach 5.3 |
| R6 | 05/2026 | AE 4.500,00 €, ZB 2,9 %, kinderlos, nicht SN | KV AN 393,75; PV AN 108,00 (2,4 %), PV AG 81,00; RV AN 418,50; AV AN 58,50 | eigene Berechnung nach 8 |
| R7 | 05/2026 | AE 7.000,00 €, ZB 2,5 %, SN, 3 Kinder < 25 | KV AN 496,97 (BBG 5.812,50); PV AN 104,63 (2,3 − 0,5 = 1,8 %), PV AG 75,56; RV AN 651,00; AV AN 91,00 | eigene Berechnung |
| R8 | 05/2026 | Minijob AE 603,00 €, GKV, RV-pflichtig | RV gesamt 112,16, AG 90,45, AN 21,71; KV-Pauschale 78,39; Pauschsteuer 12,06 | eigene Berechnung nach 6 |
| R9 | 05/2026 | Minijob AE 150,00 € | RV gesamt round2(175 × 18,6 %) = 32,55; AG 22,50; AN 10,05 | eigene Berechnung (§ 163 Abs. 8 SGB VI) |
| R10 | 05/2026 | PKV, AE 8.000 €, Prämie KV 700 €, PV 80 € | Zuschuss KV min(350,00; 508,59) = 350,00; PV min(40,00; 104,63) = 40,00 | Abschnitt 7 |

## 11. Quellen

| Thema | Quelle |
|---|---|
| Beitragsberechnung, Rundung, Aufteilung Übergangsbereich | § 2 BVV (aktuell): https://www.gesetze-im-internet.de/beitrvv/__2.html; Fassung ab 01.07.2019: https://www.buzer.de/gesetz/7193/al72987-0.htm |
| Übergangsbereich, Faktor F, GSV | § 20 SGB IV: https://www.gesetze-im-internet.de/sgb_4/__20.html; lohn-info.de Entwicklung: https://lohn-info.de/gleitzone_entwicklung.html; Beispiel 2026: https://lohn-info.de/uebergangsbereich_gleitzone_2026.html; DRV-Lexikon: https://www.deutsche-rentenversicherung.de/DRV/DE/Experten/Arbeitgeber-und-Steuerberater/summa-summarum/Lexikon/U/uebergangsbereich.html; Gemeinsames Rundschreiben Übergangsbereich vom 20.12.2022 (DRV summa summarum) |
| Geringfügigkeitsgrenze | § 8 Abs. 1a SGB IV; Mindestlohnanpassungsverordnungen (4. MiLoV: 12,41/12,82; 5. MiLoV: 13,90/14,60) |
| BBG, JAEG 2027 | DRV Meldung 20.11.2026: https://www.deutsche-rentenversicherung.de/DRV/DE/Ueber-uns-und-Presse/Presse/Meldungen/2026/261120-sv-rechengroessen-vo-2027; Bundesrat-Drs. 576/26; BMAS-Seite SV-Rechengrößenverordnung 2027 |
| BBG 2020–2026 | SV-Rechengrößenverordnungen (gesetze-im-internet.de, z. B. https://www.gesetze-im-internet.de/svbezgrv_2026/); Bundesregierung „Beitragsbemessungsgrenzen 2024“; Zweitquelle: PAP-XML im Repo (Konstanten BBGRV/BBGKVPV) |
| Ø-Zusatzbeitrag | BMG-Bekanntmachungen im BAnz (z. B. BAnz AT 10.11.2025 B7 für 2026); BMG-Pressemitteilung „Zusatzbeitragssatz GKV 2027 festgelegt“ (30.10.2026): https://www.bundesgesundheitsministerium.de/presse/pressemitteilungen/zusatzbeitragssatz-gkv-2027-festgelegt; Zweitquelle 2020–2025: PAP-Konstante KVSATZAG |
| Pflegeversicherung | §§ 55, 58 SGB XI; PUEG (BGBl. 2023 I Nr. 155); DRV-FAQ Beitragsstaffelung: https://www.deutsche-rentenversicherung.de/SharedDocs/FAQ/Pflegeversicherung/beitragsstaffelung/faq-liste-beitragsstaffelung-pflegeversicherung.html; TK: https://www.tk.de/firmenkunden/versicherung/beitraege-faq-und-mehr/pv-beitraege/bis-zu-welchem-alter-der-kinder-gelten-abschlaege-bei-pv-2148702 |
| PNOG 2027 (Kinderlosenzuschlag 0,9) | BMG „Kabinett beschließt Pflegeneuordnungsgesetz“: https://www.bundesgesundheitsministerium.de/presse/pressemitteilungen/kabinett-beschliesst-pflegeneuordnungsgesetz; BT-Drs. 21/8869 |
| RV-Satz 2027 | Rentenversicherungsbericht 2026 (Kabinett 18.11.2026), Berichte: Deutsche Handwerks-Zeitung, cash-online |
| Minijob 2027 (KV 17,5 %, Pauschsteuer) | Minijob-Zentrale Chronologie: https://magazin.minijob-zentrale.de/aktuelle-minijob-vorhaben/; Büttner & Kollegen zum GKV-Beitragssatzstabilisierungsgesetz: https://www.buettner-kollegen.de/gkv-beitragssatzstabilisierungsgesetz-was-ab-2027-und-2028-auf-arbeitgeber-lohnbueros-und-berater-zukommt/ |
| PKV-Zuschuss | § 257 SGB V, § 61 SGB XI; TK Firmenkunden „Höhe Arbeitgeberzuschuss zur PKV“: https://www.tk.de/firmenkunden/versicherung/beitraege-faq-und-mehr/arbeitsentgelt/hoehe-arbeitgeberzuschuss-zur-privaten-krankenversicherung-2034496; Barmer Lexikon „Beitragszuschuss“ |
| Minijob RV, Mindestbemessung | § 172 Abs. 3 SGB VI, § 163 Abs. 8 SGB VI, § 249b SGB V, § 40a Abs. 2 EStG |

Nicht abrufbar war: `https://www.gesetze-im-internet.de/bvv_2006/__2.html` (falscher Pfad; korrekt ist `beitrvv`).
