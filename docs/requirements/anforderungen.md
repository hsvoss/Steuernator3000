# Anforderungen – Steuernator3000 v1

Stand: 04.12.2026 · Fachliche Grundlagen: `docs/domain/sozialversicherung-rechengroessen.md`,
`docs/domain/pap-eingabeparameter.md`, `docs/domain/glossar.md` · Offene Punkte: `docs/requirements/offene-punkte.md`

## 1. Produktvision

Ein Brutto-Netto-Rechner für Angestellte in Deutschland für die Abrechnungsjahre **2020–2027**, der

* Lohnsteuer, Solidaritätszuschlag und Kirchensteuer-Bemessungsgrundlage **centgenau wie der BMF-Programmablaufplan** liefert,
* Sozialversicherungsbeiträge **exakt nach Gesetz** (inkl. Übergangsbereich, Minijob, Sachsen, PV-Kinderstaffelung, PKV-Zuschuss) berechnet,
* transparent zeigt, **wie viel vom Brutto bleibt** – für ein Gehalt (Tabelle) und über den ganzen Gehaltsbereich (Grafik),
* offen sagt, wenn ein Rechtsstand fehlt oder vorläufig ist, statt zu schätzen.

Vorbild der Oberfläche: `brutto-netto-rechner.html` (Prototyp, Stand 2026, rechnet nur näherungsweise im Browser).
v1 ersetzt die Näherung durch die Backend-Berechnung.

## 2. Nutzerrollen

* **Arbeitnehmer:in** – will Netto für das eigene Gehalt und Alternativen (Gehaltsverhandlung, Steuerklassenwahl) kennen.
* **Arbeitgeber / Personaler:in** – will Arbeitgeberkosten (Brutto + AG-Anteile) sehen.
* **Fachprüfer:in (QA)** – will Ergebnisse gegen BMF-Rechner und Krankenkassen-Rechner abgleichen.

## 3. User Stories und Akzeptanzkriterien

### US-01 Netto für ein Monatsgehalt berechnen

Als Arbeitnehmer:in möchte ich mein Monatsbrutto eingeben und sofort mein Netto sehen.

* **AC-01.1** Given Jahr 2026, Monat 5, Monat, 4.500,00 €, Stkl I, 0 Kinder, 30 Jahre, NRW, keine Kirche, GKV ZB 2,9 %
  When ich berechne Then sind die AN-Beiträge KV 393,75 €, PV 108,00 €, RV 418,50 €, AV 58,50 €
  (Referenz R6) und Lohnsteuer/Soli entsprechen exakt dem BMF-Ergebnis mit PAP `Lohnsteuer2026`.
* **AC-01.2** Given eine gültige Eingabe When die Antwort kommt Then gilt (wie in `docs/architecture/overview.md`) `netCents = taxableGrossCents − taxes.totalCents − socialInsurance.totalCents` (gesetzliches Netto inkl. Sachbezug) und `payoutCents = netCents − Sachbezug` (bei PKV: `socialInsurance.healthCents/careCents` = Eigenanteil Prämie − Zuschuss), und alle Beträge sind ganze Cent. Die Spec-Beschreibung von `netCents` ist hier mehrdeutig (siehe offene Punkte).
* **AC-01.3** Given eine Eingabe When ich zwischen „Monat“ und „Jahr“ umschalte Then wird das Brutto umgerechnet (×12 / ÷12) und das Ergebnis im gewählten Zeitraum angezeigt.

### US-02 Jahresgehalt eingeben

Als Nutzer:in möchte ich alternativ mein Jahresbrutto eingeben.

* **AC-02.1** Given `payPeriod = YEARLY` When berechnet wird Then wird die Lohnsteuer mit `LZZ = 1` und `RE4 = Jahresbrutto` ermittelt
  und die SV aus `round2(Jahresbrutto/12)` mit dem Rechtsstand des gewählten Monats × 12 (Festlegung v1, siehe offene Punkte).
* **AC-02.2** Given `payPeriod = YEARLY` und `month` fehlt Then gilt Rechtsstand Dezember.

### US-03 Steuerklasse, Kinder, Kirchensteuer, Bundesland

* **AC-03.1** Given Stkl I–VI When ich eine Klasse wähle Then wird `STKL` entsprechend belegt; bei V/VI ist `ZKF = 0`.
* **AC-03.2** Given Kirchensteuer an und Bundesland BY oder BW Then Kirchensteuer = `BK × 8 %`, sonst `BK × 9 %`; Kirchensteuer aus → 0 und `R = 0`.
* **AC-03.3** Given Kinder-Stepper = n (UI) Then setzt das Frontend `childAllowanceFactor = n × 0,5` (Stkl I, II, IV; Stkl III: `n × 1,0`), `childrenUnder25 = n`, `parent = n > 0` (UI-Vereinfachung, im Hinweistext erklärt).
* **AC-03.4** Given Bundesland SN und GKV Then PV-AN-Satz = Sachsen-Satz (2026: 2,3 % ± Zuschlag/Abschläge) und PAP `PVS = 1`.
* **AC-03.5** Given Steuerklasse IV mit Faktor 0,912 Then `af = 1, f = 0.912`; bei jeder anderen Steuerklasse wird ein Faktor mit HTTP 400 abgelehnt.

### US-04 Krankenversicherung: GKV mit Zusatzbeitrag oder PKV

* **AC-04.1** Given GKV ohne Zusatzbeitragseingabe Then gilt der durchschnittliche Zusatzbeitrag des Jahres (2026: 2,9 %), und die UI zeigt ihn als Platzhalter „Ø 2026: 2,9 %“.
* **AC-04.2** Given GKV, ZB 3,0 %, 05/2026, 1.000 € (Übergangsbereich), 1 Kind Then AN-KV 50,02 €, AG-KV 100,30 € (Referenz R1).
* **AC-04.3** Given PKV mit Prämie KV 700 € und PV 80 €, AG-Zuschuss an, 05/2026, 8.000 € Then Zuschuss KV 350,00 €, PV 40,00 € und der Abzug „PKV (Eigenanteil)“ beträgt 390,00 €.
* **AC-04.4** Given PKV-Prämie 1.400 € Then ist der Zuschuss auf den Höchstzuschuss gedeckelt (2026: KV 508,59 €, PV 104,63 €; Sachsen PV 75,56 €), und die UI-Hinweiszeile nennt den Höchstbetrag des Jahres.
* **AC-04.5** Given PKV und 2026 Then werden `PKV = 1`, `PKPV = Prämie`, `PKPVAGZ = Zuschuss` an den PAP übergeben; Given PKV und 2025 Then `PKV = 2` (mit Zuschuss) bzw. `1`.
* **AC-04.6** Given PKV und Jahresbrutto unter der Versicherungspflichtgrenze Then enthält `warnings` einen Hinweis (keine Ablehnung).

### US-05 Minijob und Übergangsbereich

* **AC-05.1** Given 05/2026 und 603,00 € Then `employmentType = MINIJOB`, Lohnsteuer 0, AN-Abzug nur RV 21,71 €; Arbeitgeberkosten enthalten KV-Pauschale 78,39 €, RV 90,45 €, Pauschsteuer 12,06 € (Referenz R8).
* **AC-05.2** Given 05/2026 und 603,01 € Then `employmentType = TRANSITION_ZONE` und AN-Beiträge sind nahe 0 (BE_AN = 0,01 €).
* **AC-05.3** Given 2.000,00 € Then Übergangsbereich mit BE = AE (Kontinuität); 2.000,01 € → `REGULAR`.
* **AC-05.4** Given 09/2022 und 500 € Then Übergangsbereich nach Fassung A (G 450, OG 1.300, F 0,7509); Given 10/2022 und 500 € Then Minijob (G 520).
* **AC-05.5** Given Minijob und `pensionInsured = false` Then AN-RV = 0, AG-RV 15 % bleibt.

### US-06 Pflegeversicherung: Kinder und Alter

* **AC-06.1** Given 2026, kinderlos, 23 Jahre Then PV-AN-Satz 2,4 % (1,8 + 0,6); Given 22 Jahre Then 1,8 %.
* **AC-06.2** Given 2026, 3 Kinder unter 25 Then PV-AN-Satz 1,3 % (1,8 − 2 × 0,25); Given 6 Kinder unter 25 Then 0,8 % (max. 4 Abschläge).
* **AC-06.3** Given 06/2023 und 3 Kinder Then **kein** Abschlag (erst ab 07/2023), PV-AN 1,525 %.
* **AC-06.4** Given `parent = true`, `childrenUnder25 = 0` (alle Kinder ≥ 25) Then kein Zuschlag, kein Abschlag.
* **AC-06.5** Given `childrenUnder25 > 0` und `parent = false` Then HTTP 400 (`VALIDATION_FAILED`) – oder automatisch `parent = true` (Entscheidung siehe offene Punkte; Vorschlag: automatisch, mit Warnung).

### US-07 Grafik „Wie viel vom Brutto bleibt“

Als Nutzer:in möchte ich sehen, wie sich Netto und Abzüge über alle Gehälter verteilen.

* **AC-07.1** x-Achse: Jahresbrutto 0 bis 130.000 €; y-Achse: € pro Monat.
* **AC-07.2** Gestapelte Flächen von unten nach oben: Netto (Auszahlung, blau), RV, AV, KV (bzw. „PKV (Eigenanteil)“), PV, Lohnsteuer, Soli, Kirchensteuer – jede Abzugsart eine Fläche; Flächen mit durchgängig 0 werden ausgeblendet.
* **AC-07.3** Legende **rechts** neben der Grafik, gruppiert „Steuern“ / „Sozialversicherung“ / „Auszahlung“ in Stapelreihenfolge; auf schmalen Bildschirmen unterhalb.
* **AC-07.4** Gestrichelte senkrechte Linien bei den Beitragsbemessungsgrenzen des gewählten Jahres/Monats: „BBG KV/PV“ und „BBG RV/AV“ (bis 2024 BBG des Rechtskreises) mit Beschriftung (Jahreswert); Werte aus `GET /api/v1/years/{year}/parameters`.
* **AC-07.5** Faustformel-Linie `Netto/Monat ≈ 0,53 × Brutto/Monat + 502 €` als **dünne (1 px), rot gestrichelte** Linie über den ganzen x-Bereich, Legendeneintrag „Faustformel (0,53 × Brutto + 502 €)“.
* **AC-07.6** Die Kurve wird mit **einem** Aufruf `POST /api/v1/calculations/net-salary/curve` geladen (Standard: 1.200 € bis 130.000 € in 600-€-Schritten ≈ 215 Punkte; max. 300 Punkte für die UI).
* **AC-07.7** Ziehen/Klicken in die Grafik wählt ein Jahresgehalt; senkrechte Markierung mit „Auszahlung x €/Monat“ und „y € brutto/Jahr“; Eingabefeld und Tabelle aktualisieren sich.
* **AC-07.8** Netto-Werte als Punkte mit Beschriftung an runden Jahresgehältern (20k-Schritte, schmal 40k).
* **AC-07.9** Given ein Monat ohne PAP (z. B. 03/2024) Then zeigt die Grafik keinen Kurvenverlauf, sondern die Meldung zu `PAP_NOT_AVAILABLE`.

### US-08 Tabelle der Abzüge

* **AC-08.1** Für das gewählte Gehalt zeigt eine Tabelle je Abzugsart: **Betrag**, **Anteil am Brutto** (%, 1 Nachkommastelle), **kumuliert** (% am Brutto, aufsummiert in Stapelreihenfolge).
* **AC-08.2** Zwischensummenzeilen „**Sozialversicherung gesamt**“ (nach RV, AV, KV, PV) und „**Steuern gesamt**“ (nach Lohnsteuer, Soli, Kirchensteuer), darunter „Abzüge gesamt“ und „Netto“ mit **Netto-Quote** (Netto/Brutto in %).
* **AC-08.3** Beträge in Monat oder Jahr je nach Umschalter; Euro-Formatierung `de-DE`, 2 Nachkommastellen in der Tabelle.
* **AC-08.4** Arbeitgeberkosten (Brutto + AG-Anteile, ohne Umlagen) als Hinweiszeile.

### US-09 Rechtsstand und Verfügbarkeit

* **AC-09.1** Given ein Monat ohne PAP (07/2023–12/2024, 2027 bis XML vorliegt) Then HTTP 422 mit `code = PAP_NOT_AVAILABLE` und verständlicher Meldung; keine Schätzung.
* **AC-09.2** `GET /api/v1/years` liefert je Jahr `AVAILABLE`/`PARTIAL`/`UNAVAILABLE` und die PAP-Versionen mit Gültigkeitsmonaten.
* **AC-09.3** Given ein Monat mit vorläufigen Rechengrößen (2027: Kinderlosenzuschlag, RV-Satz, Faktor F, Pauschsteuer) Then enthält die Antwort eine Warnung „vorläufige Rechengrößen“.
* **AC-09.4** `GET /api/v1/years/{year}/parameters?month=m` liefert die SV-Rechengrößen des Monats inkl. Quellenangaben.

### US-10 Arbeitgeberkosten

* **AC-10.1** Given regulär beschäftigt Then `employer.*Cents` enthalten die AG-Anteile je Zweig und `totalCostCents = taxableGrossCents + socialInsuranceCents`.
* **AC-10.2** Given PKV mit Zuschuss Then erscheint der Zuschuss als AG-Kosten KV/PV.

## 4. Nichtfunktionale Anforderungen

| ID | Anforderung | Messkriterium |
|---|---|---|
| NFA-01 Centgenauigkeit Steuer | LSt, Soli, BK identisch mit BMF-Prüftabellen / BMF-Rechner | 100 % Übereinstimmung aller Referenzfälle unter `docs/testing/`; 0 Cent Abweichung |
| NFA-02 Centgenauigkeit SV | Beiträge je Zweig nach § 2 BVV gerundet | Referenzfälle R1–R10 und Krankenkassen-Rechner (z. B. vdek Übergangsbereichsrechner) ohne Abweichung |
| NFA-03 Geld-Datentypen | kein `double`/`float` für Geld | Code-Review/ArchUnit-Regel |
| NFA-04 Performance Kurve | 300 Kurvenpunkte | Serverantwort < 500 ms (p95, warmer Server, ein Kern) |
| NFA-05 Performance Einzelrechnung | | < 50 ms p95 |
| NFA-06 Barrierefreiheit | WCAG 2.1 AA / BITV 2.0 | Tastaturbedienung aller Eingaben (Segment-Controls mit Pfeiltasten), sichtbarer Fokus, Kontrast ≥ 4,5:1, `aria-live` für Ergebnis, Grafik mit Textalternative (Tabelle US-08 ist die zugängliche Alternative), `prefers-reduced-motion` respektieren, Bedienung bis 200 % Zoom und 320 px Breite |
| NFA-07 Datenschutz | **keine Speicherung personenbezogener Eingaben** | Keine Persistenz von Requests; keine Gehalts-/Personenwerte in Logs (nur Statuscode, Dauer, PAP-Version); keine Cookies/Tracking; Verarbeitung nur im Request-Scope; DSGVO-Hinweis im Footer |
| NFA-08 Transparenz | jede Rechengröße mit Quelle | `ParameterRepository`-Werte tragen Quellenhinweis; API `sources` |
| NFA-09 Nachvollziehbarkeit | angewandte Sätze und Bemessungsgrundlagen ausweisen | `appliedRates`, `papVersion` in jeder Antwort |
| NFA-10 Responsiv | Laptop: Eingaben links, Ergebnis rechts; Telefon: Ergebnis oben, schwebende Netto-Leiste | gemäß Prototyp |
| NFA-11 Sprache | Oberfläche Deutsch, Zahlen `de-DE` | |
| NFA-12 Erweiterbarkeit | neue Jahre ohne Codeänderung der Fachlogik | neuer PAP + neuer Parametersatz genügt |

## 5. Abgrenzung (nicht in v1)

* Einmalzahlungen / sonstige Bezüge (Weihnachts-, Urlaubsgeld, Abfindungen, Fünftelregelung), anteilige Monate, Teillohnzahlungszeiträume
* Versorgungsbezüge, Betriebsrenten, Altersvollrentner-Sonderregeln (AG-Anteil bei RV-/AV-Freiheit)
* **Kirchensteuer-Kappung** und Mindestkirchensteuer; Kirchgeld
* Hinzurechnungsbetrag, Faktorverfahren-Berechnung des Faktors (nur Eingabe), Lohnsteuer-Jahresausgleich, Einkommensteuerveranlagung
* Umlagen U1/U2/U3, Unfallversicherung, Insolvenzgeld; Künstlersozialabgabe
* Mehrfachbeschäftigung, kurzfristige Beschäftigung, Minijob im Privathaushalt, Azubis (Übergangsbereich gilt nicht; 325-€-Grenze), Bestandsschutzfälle Übergangsbereich, FSJ/BFD
* Knappschaftliche Rentenversicherung, berufsständische Versorgungswerke (nur `pensionInsured = false`)
* Ermäßigter KV-Beitragssatz (ohne Krankengeld), Beitragszuschlag Familienversicherung (ab 2028)
* Entgeltumwandlung (bAV), steuerfreie Zuschläge, Sachbezüge außer pauschalem geldwertem Vorteil
* Wochen-/Tageslohn (`LZZ` 3/4)
* Speicherung von Profilen/Accounts

## 6. Offene Punkte

Siehe `docs/requirements/offene-punkte.md` (fehlende PAPs, vorläufige 2027-Werte, Spec-Änderungsvorschläge, Rundungs- und
Auslegungsfragen).
