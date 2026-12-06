# PAP-Eingabeparameter – Mapping aus der fachlichen Eingabe

> Grundlage: die `<INPUTS>`-Kommentare der XML-Dateien in `tax-engine/src/main/pap/` (gelesen am 04.12.2026) sowie die
> Verwendung der Variablen im Programmablauf (`MPARA`, `UPEVP`, `MVSP`/`MVSPKVPV`, `MRE4ALTE`, `MSOLZ`).
> Fachliche Eingabe = `NetSalaryRequest` aus `api/openapi.yaml`. SV-Rechengrößen: `sozialversicherung-rechengroessen.md`.

## 1. PAP-Versionen und Eingabe-Sets

| PAP-Datei (Klasse) | Gültig | Eingaben, die von 2020 abweichen |
|---|---|---|
| `Lohnsteuer2020` | 01–12/2020 | Basis: `af AJAHR ALTER1 ENTSCH f JFREIB JHINZU JRE4 JVBEZ KRV KVZ LZZ LZZFREIB LZZHINZU PKPV PKV PVS PVZ R RE4 SONSTB STERBE STKL VBEZ VBEZM VBEZS VBS VJAHR VKAPA VMT ZKF ZMVB JRE4ENT SONSTENT` |
| `Lohnsteuer2021` | 01–12/2021 | wie 2020 |
| `Lohnsteuer2022BisMai` | 01–05/2022 | + `MBV` |
| `Lohnsteuer2022AbJuni` | 06–12/2022 | wie 2022BisMai |
| `Lohnsteuer2023BisJuni` | 01–06/2023 | wie 2022 |
| *Lohnsteuer2023AbJuli* | 07–12/2023 | **fehlt im Repo** – erwartet: + `PVA` (PUEG) |
| *Lohnsteuer2024* / *2024Dezember* | 01–11/2024, 12/2024 | **fehlt im Repo** – erwartet: mit `PVA`, `KRV` 0/1/2 (BBG Ost/West gab es 2024 noch) |
| `Lohnsteuer2025` | 01–12/2025 | − `ENTSCH VKAPA VMT`; + `PVA`; `KRV` neue Bedeutung (0/1) |
| `Lohnsteuer2026` | 01–12/2026 | + `ALV`, `PKPVAGZ`; `PKV` nur noch 0/1; alle Eingaben mit Default |
| *Lohnsteuer2027* | 01–12/2027 | **fehlt** (nur Entwurf) |

Wichtig für den Codegenerator: In 2020–2025 haben viele Eingaben **keinen** `default` (z. B. `AJAHR`, `ALTER1`, `JFREIB`,
`KRV`, `KVZ`, `LZZ`, `R`, `RE4`, `STKL`, `ZKF`, `VBEZ` …). Die Fassade `LohnsteuerEngine` muss **alle** Eingaben
explizit belegen (Zahlen 0 bzw. `BigDecimal.ZERO`), sonst entstehen `null`-Werte. Im 2026er XML steht bei `VJAHR` der
Tippfehler `defaul="0"` – Default wird dort nicht wirksam.

## 2. Mapping je Eingabe

Legende Spalte „Versionen“: 20 = 2020, 21 = 2021, 22a/22b = 2022BisMai/AbJuni, 23a = 2023BisJuni, 25 = 2025, 26 = 2026.

### 2.1 Zeitraum, Lohn, Steuermerkmale

| PAP | Typ / Einheit | Wertebereich | Versionen | Belegung aus fachlicher Eingabe |
|---|---|---|---|---|
| `LZZ` | int | 1 = Jahr, 2 = Monat, 3 = Woche, 4 = Tag | alle | `payPeriod == YEARLY ? 1 : 2`. Kurvenpunkte (Monatsbeträge): `2`. |
| `RE4` | BigDecimal, **Cent**, für den LZZ | ≥ 0 | alle | Steuerpflichtiger Arbeitslohn des LZZ: `grossCents + companyCarBenefit` (MONTHLY: Monatswert; YEARLY: Jahresbrutto + 12 × Sachbezug). Bei MINIJOB **kein** PAP-Aufruf (Pauschsteuer durch AG). Übergangsbereich: volles RE4 (keine Reduktion). |
| `STKL` | int | 1–6 | alle | `taxClass` |
| `ZKF` | BigDecimal, 1 Nachkommastelle | 0, 0.5, 1, 1.5 … | alle | `childAllowanceFactor`; bei `STKL` 5 oder 6 **immer 0** (Kommentar: „nur bei Steuerklassen I, II, III und IV“). |
| `af` | int | 0/1 | alle (Default 1!) | `1`, wenn `taxClass == 4` **und** `factor` gesetzt, sonst **`0`**. Achtung: XML-Default ist 1; `f` wirkt im PAP unabhängig von der Steuerklasse auf `LSTJAHR`, `JBMG`, `SOLZSBMG`. |
| `f` | double, 3 Nachkommastellen | 0.001–0.999 (1.0 = neutral) | alle | `factor` bei Faktorverfahren, sonst `1.0`. Hinweis: `double` im PAP-Original; die Fassade übergibt exakt 3 Nachkommastellen. |
| `R` | int | 0 = keine Religion, > 0 = kirchensteuerpflichtig | alle | `churchMember ? 1 : 0`. **Pflicht** für Kirchensteuer: Nur bei `R > 0` berechnet der PAP `BK` (sonst `BK = 0`). |
| `ALTER1` | int | 0/1 | alle | `1`, wenn das 64. Lebensjahr **vor Beginn** des Kalenderjahres vollendet war (§ 24a EStG): `geburtsjahr <= jahr − 65`. Mit API-Feld `age` nur näherungsweise: `age − 1 >= 64` am 1.1. ⇒ ohne Geburtsjahr unscharf (siehe Spec-Vorschläge). Default v1: `0`, wenn `age` fehlt. |
| `AJAHR` | int | Kalenderjahr | alle | `geburtsjahr + 65` (das auf die Vollendung des 64. Lebensjahres folgende Jahr); nur relevant bei `ALTER1 = 1`, sonst `0`. |
| `LZZFREIB` | BigDecimal, Cent, für den LZZ | ≥ 0 | alle | **Freibetrag für laufenden Arbeitslohn** (ELStAM). MONTHLY: Monatsfreibetrag; YEARLY: Jahresfreibetrag. → Spec-Vorschlag: API-Feld `annualTaxAllowanceCents` hierauf abbilden (MONTHLY: `round_down(annual / 12)`? – siehe offene Punkte). |
| `JFREIB` | BigDecimal, Cent, Jahr | ≥ 0 | alle | Wird im PAP **nur in `MSONST` (sonstige Bezüge)** verwendet. Für laufenden Lohn wirkungslos. Belegung: Jahresfreibetrag (gleicher Wert wie oben); da v1 keine sonstigen Bezüge kennt, praktisch ohne Effekt. |
| `LZZHINZU`, `JHINZU` | Cent | ≥ 0 | alle | `0` (Hinzurechnungsbetrag nicht in v1). |

### 2.2 Vorsorgepauschale – Sozialversicherungsmerkmale

| PAP | Typ / Einheit | Wertebereich | Versionen | Belegung |
|---|---|---|---|---|
| `KRV` | int | **20–23a: 0 = RV-pflichtig, BBG West; 1 = RV-pflichtig, BBG Ost; 2 = nicht in der gesetzlichen RV** | 20, 21, 22a, 22b, 23a (erwartet auch 23b, 24) | `!pensionInsured ? 2 : (rechtskreisOst ? 1 : 0)`. `rechtskreisOst` = Beschäftigungsort BB, MV, SN, ST, TH oder Berlin-Ost (siehe Spec-Vorschlag zu Berlin). |
| `KRV` | int | **25, 26: 0 = pflichtversichert in GRV oder berufsständischer Versorgung bzw. befreit und freiwillig versichert (allgemeine BBG); 1 = sonst** | 25, 26 | `pensionInsured ? 0 : 1`. (Mitglieder berufsständischer Versorgungswerke sind fachlich `0` – in v1 nicht unterscheidbar.) |
| `ALV` | int | 0 = AV-pflichtig, 1 = nicht | **nur 26** | `unemploymentInsured ? 0 : 1`. Wirkung: bei 1 entfällt die Höchstbetragsberechnung `MVSPHB`. |
| `PKV` | int | **20–25: 0 = GKV; 1 = PKV ohne AG-Zuschuss; 2 = PKV mit AG-Zuschuss** | 20–25 | `STATUTORY`/`VOLUNTARY_STATUTORY` → `0`; `PRIVATE` → `employerSubsidy ? 2 : 1`. Bei 2 zieht der PAP einen **typisierten** AG-Zuschuss (`ZRE4VP × (KVSATZAG + PVSATZAG)`) ab – nicht den tatsächlichen. |
| `PKV` | int | **26: 0 = GKV; 1 = PKV** | 26 | `PRIVATE ? 1 : 0` |
| `PKPV` | BigDecimal, **Cent, immer Monatsbetrag** (unabhängig von `LZZ`) | ≥ 0 | alle | Bei `PRIVATE`: Monatsbeitrag zur **Basis**-Kranken- und Pflege-Pflichtversicherung (§ 10 Abs. 1 Nr. 3 EStG) = `privateMonthlyPremiumCents` (v1-Vereinfachung: gesamte Prämie als Basisbeitrag; Wahlleistungsanteile sind eigentlich herauszurechnen). Sonst `0`. |
| `PKPVAGZ` | BigDecimal, **Cent, immer Monatsbetrag** | ≥ 0 | **nur 26** | Tatsächlicher monatlicher AG-Zuschuss zur Basis-KV/PV = `zuschussKV + zuschussPV` aus `payroll-core` (Rechengrößen-Dok. Abschnitt 7); `0` bei `employerSubsidy = false` oder GKV. ⇒ Reihenfolge: SV/Zuschuss **vor** Lohnsteuer berechnen. |
| `KVZ` | BigDecimal, **Prozent**, 2 Nachkommastellen (z. B. `2.50`) | 0–10 | alle | GKV: kassenindividueller **voller** Zusatzbeitragssatz `additionalContributionRatePercent` (fehlt er: Ø-ZB des Jahres). PKV: `0`. Im PAP: `KVSATZAN = KVZ/2/100 + 0,07`. Hinweis 20–23a: Kommentar spricht vom „einkommensbezogenen Zusatzbeitragssatz“ – gleiche Bedeutung. |
| `PVS` | int | 0/1 | alle | `federalState == SN ? 1 : 0` (Besonderheit Sachsen). |
| `PVZ` | int | 0/1 | alle | `1`, wenn der Kinderlosenzuschlag zu zahlen ist: `!parent && age >= 23 && geburtsjahr >= 1940` (Rechengrößen-Dok. 3.2). PAP-Satz: 2020/21 +0,25 %, 2022–23a +0,35 %, 25/26 +0,6 %. |
| `PVA` | BigDecimal, Anzahl | 0–4 | **25, 26** (erwartet 23b, 24, 27) | `parent ? min(max(childrenUnder25 − 1, 0), 4) : 0`. Im PAP nur wirksam, wenn `PVZ = 0`. Für 20–23a nicht vorhanden. |

Anmerkungen:

* `PVS`, `PVZ`, `PVA`, `KVZ` wirken nur bei `PKV = 0`. Trotzdem fachlich korrekt belegen.
* Bei Minijob erfolgt kein PAP-Aufruf (Lohnsteuer = 0, Pauschsteuer AG). Bei Übergangsbereich normaler Aufruf.
* Die PAP-internen SV-Rechengrößen (BBG, Sätze) sind **nur** für die Vorsorgepauschale da und dürfen nicht für die
  SV-Beitragsberechnung verwendet werden (Regel „Rechengrößen nur an einer Stelle“).

### 2.3 Nicht genutzte Eingaben (v1: immer 0)

| PAP | Versionen | Bedeutung | Belegung v1 |
|---|---|---|---|
| `SONSTB`, `STERBE`, `SONSTENT`, `JRE4`, `JRE4ENT` | alle | sonstige Bezüge / Entschädigungen / voraussichtlicher Jahresarbeitslohn | 0 (keine Einmalzahlungen in v1) |
| `VMT`, `VKAPA`, `ENTSCH` | 20–23a (erwartet bis 24) | Vergütung mehrjährige Tätigkeit, Kapitalauszahlungen | 0 |
| `MBV` | ab 22a | nicht zu besteuernde Vorteile Vermögensbeteiligungen | 0 |
| `VBEZ`, `VBEZM`, `VBEZS`, `VBS`, `VJAHR`, `JVBEZ`, `ZMVB` | alle | Versorgungsbezüge | 0 |

## 3. Ausgaben (nur die genutzten)

| PAP | Einheit | Verwendung |
|---|---|---|
| `LSTLZZ` | Cent, für LZZ | `taxes.incomeTaxCents` |
| `SOLZLZZ` | Cent, für LZZ | `taxes.solidaritySurchargeCents` |
| `BK` | Cent, für LZZ | `taxes.churchTaxBaseCents`; Kirchensteuer = `BK × 8 %` (BY, BW) bzw. `9 %` (übrige), nur wenn `R > 0`. Rundung Kirchensteuer: abrunden auf Cent (Architektur-Doku); Kappung nicht in v1. |

## 4. Beispiel-Belegung (05/2026, monatlich)

Eingabe: 4.500 € brutto, Stkl I, ZKF 0, kinderlos, 30 Jahre, NRW, ev., GKV ZB 2,9 %, RV/AV-pflichtig.

```
LZZ=2  RE4=450000  STKL=1  ZKF=0  af=0  f=1.0  R=1  ALTER1=0  AJAHR=0
KRV=0  ALV=0  PKV=0  PKPV=0  PKPVAGZ=0  KVZ=2.90  PVS=0  PVZ=1  PVA=0
LZZFREIB=0  JFREIB=0  LZZHINZU=0  JHINZU=0  sonstige=0
```

Gleiche Eingabe 06/2021 (PAP `Lohnsteuer2021`): zusätzlich `KRV=0` (West), `PKV=0`, `PVA` existiert nicht, `ENTSCH=VMT=VKAPA=0`.
