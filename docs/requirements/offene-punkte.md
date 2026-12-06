# Offene Punkte, Lücken und Risiken

Stand: 04.12.2026 · Verantwortlich: Requirements Engineering · Bezug: `docs/domain/sozialversicherung-rechengroessen.md`

## 1. Fehlende Rechtsgrundlagen (PAP)

| Zeitraum | Fehlender PAP | Auswirkung | Maßnahme |
|---|---|---|---|
| 07–12/2023 | `Lohnsteuer2023AbJuli` (PUEG: PV-Sätze, neue Eingabe `PVA`) | Lohnsteuer nicht berechenbar → 422 `PAP_NOT_AVAILABLE`; SV wäre berechenbar | XML aus BMF-Archiv oder verlässlichem Spiegel beschaffen; Prüfsumme/Referenzfälle |
| 01–11/2024 | `Lohnsteuer2024` | dto. | dto. |
| 12/2024 | `Lohnsteuer2024Dezember` (Grundfreibetrag-Anhebung rückwirkend) | dto. | dto. |
| 2027 | `Lohnsteuer2027` (nur PDF-Entwurf) | ganz 2027 → 422 | XML-Veröffentlichung abwarten (i. d. R. Nov./Dez.); zusätzlich abhängig vom **Einkommensteuerreformgesetz 2027** (Grundfreibetrag 12.564 €, AN-Pauschbetrag 1.430 € geplant; am 04.12.2026 nicht verabschiedet) |

Fragestellung an Produkt/Architektur: Soll die API in diesen Zeiträumen wenigstens die **SV-Beiträge** liefern (Teilergebnis
mit Warnung) oder komplett 422? Aktuelle Spec/CLAUDE.md: komplett 422. Empfehlung: so lassen (keine halben Nettos).

## 2. Vorläufige bzw. unsichere Werte 2027 (im Code `provisional = true`)

| Wert | Stand 04.12.2026 | Verwendeter Wert | Auslöser für Korrektur |
|---|---|---|---|
| PV-Kinderlosenzuschlag 2027 | geltendes Recht 0,6 %; PNOG-Regierungsentwurf: 0,9 % (1. Lesung 05.11.2026) | **0,6 %** | Verkündung PNOG im BGBl. |
| RV-Beitragssatz 2027 | 18,6 % laut Rentenversicherungsbericht 2026; Bekanntmachung nicht gefunden | **18,6 %** | Beitragssatzbekanntmachung 2027 |
| Faktor F 2027 | Formel geändert (GKV-Beitragssatzstabilisierungsgesetz): (14,6 + Ø-ZB + 15) / GSV = 32,5 / 42,3 = 0,7683; BAnz-Bekanntmachung bis 31.12.2026 ausstehend; Gesetzeswortlaut nur über Sekundärquellen geprüft | **0,7683** | BMAS-Bekanntmachung im BAnz |
| Minijob-Pauschsteuer 2027 | 2 % geltend; EStReformG 2027 (Entwurf): 5 % | **2 %** | Verkündung EStReformG 2027 |
| Minijob-KV-Pauschale 2027 | Gesetz verkündet (29.07.2026): allg. Satz + Ø-ZB = 17,5 % | 17,5 % | – (beschlossen; nur Ø-ZB-abhängig) |
| Geringfügigkeitsgrenze 2027 | 633 € (aus Mindestlohn 14,60 € abgeleitet; viele Sekundärquellen) – BAnz-Bekanntmachung nicht selbst eingesehen | 633 € | – |
| BBG KV 6.375 €, RV 8.850 €, JAEG 84.150 € | Bundesrat-Zustimmung 20.11.2026; Verkündung im BGBl. zum Recherchezeitpunkt ausstehend | wie genannt | Verkündung (Änderung unwahrscheinlich) |

## 3. Nicht zweifelsfrei belegte Punkte / Auslegungsfragen

1. **Rundung PV-Abschläge/-Zuschlag im Übergangsbereich:** § 2 Abs. 2 Satz 6/7 BVV verlangt getrennte Rundung (Zuschlag auf
   BE_gesamt, Abschlag auf BE_AN). lohn-info.de rechnet Abschläge mit kombiniertem Satz (z. B. 568,36 × 1,55 %). Ergebnisse
   können um 1 Cent abweichen. Festlegung: **BVV-Wortlaut (getrennt)**; gegen vdek-Übergangsbereichsrechner verifizieren.
2. **Regulärer Fall PV mit Zuschlag/Abschlag:** Umsetzung als *ein* AN-Satz inkl. Zuschlag/Abschlag mit einer Rundung
   (§ 2 Abs. 1 Satz 4 BVV). Alternative Lesart (Zuschlag gesondert runden) kann 1 Cent abweichen. Gegen einen
   Krankenkassen-Rechner (z. B. TK/AOK Beitragsrechner) prüfen.
3. **Übergangsbereich Fassung A (bis 09/2022):** Der Wortlaut § 2 Abs. 2 Satz 2 BVV a. F. spricht vom „halben … sich aus der
   Summe der Beitragssätze ergebenden Beitragssatz“. Umgesetzt wird **je Versicherungszweig** (Praxis der Spitzenverbände);
   Zuschlag in Fassung A auf die BE (Satz 5 a. F.). Gemeinsames Rundschreiben Übergangsbereich 2019/2022 wurde nicht im
   Volltext eingesehen.
4. **Minijob-RV-Aufteilung:** `RV_AN = round2(max(AE,175) × 18,6 %) − round2(AE × 15 %)` nach § 2 Abs. 1 Satz 3/5 BVV –
   nicht gegen Minijob-Zentrale-Rechner verifiziert.
5. **PKV-Zuschuss:** Prämie wird vollständig als zuschussfähige Basisabsicherung behandelt (Wahlleistungen/Krankentagegeld
   nicht getrennt). Für den PAP (`PKPV`) ist eigentlich nur der Basisanteil (§ 10 Abs. 1 Nr. 3 EStG) anzusetzen.
6. **Höchstzuschüsse 2020–2024 und 2027** sind aus BBG × Satz berechnet (nicht gegen veröffentlichte Tabellen geprüft);
   2025 und 2026 durch Krankenkassen bestätigt.
7. **JAEG 2020–2026** nur einfach belegt (nur für Warnungen genutzt).
8. **Knappschaftliche BBG** nur teilweise verifiziert (nicht implementiert).
9. **Altersgrenze Kinderlosenzuschlag monatsgenau** („ab Folgemonat nach Vollendung des 23. Lj.“) und Jahrgänge vor 1940
   sind mit `age` allein nicht exakt bestimmbar.
10. **Kinder unter 25 ohne Elterneigenschaft** (`childrenUnder25 > 0 && !parent`): Validierungsfehler oder Auto-Korrektur?
    Vorschlag: `parent` implizit `true` + Warnung.
11. **Jahresberechnung (`YEARLY`)**: Festlegung v1 = Monatsrechnung des gewählten Monats × 12 für SV, `LZZ = 1` für die
    Steuer. Unterjährige Rechtswechsel (2022: PAP und Minijobgrenze; 2023: PV) werden dabei **nicht** anteilig gerechnet.
    Alternative: 12 Monatsrechnungen summieren (fachlich exakter, aber für 2023 nur mit PAP 07–12/2023 möglich).
12. **Rechtskreis Berlin** (bis 12/2024): Ost-/West-Berlin nicht unterscheidbar; v1-Default West + Warnung.
13. **`netCents` vs. `payoutCents`**: Spec sagt „Brutto − Steuern − Sozialabgaben“ bei `grossCents` ohne Sachbezug; Architektur
    sagt Netto inkl. Sachbezug, Auszahlung = Netto − Sachbezug. Festlegung benötigt (Vorschlag: Architektur-Variante).
14. Für 2022 (Juni–Dezember) und 2023 (Juli) wechseln Rechtsstände unterjährig – die Kurve verwendet stets den Rechtsstand
    des gewählten Monats (in UI kennzeichnen).
15. 2024: Der fehlende PAP verhindert auch, die SV-Werte 2024 gegen PAP-Konstanten gegenzuprüfen (2024 nur Sekundärquellen +
    Bundesregierung).

## 4. Spec-Änderungsvorschläge (`api/openapi.yaml` – nicht geändert)

| # | Stelle | Problem | Vorschlag |
|---|---|---|---|
| S1 | `NetSalaryRequest.annualTaxAllowanceCents` | Beschreibung „Jahresfreibetrag (JFREIB)“: `JFREIB` wirkt im PAP **nur auf sonstige Bezüge**; für laufenden Lohn ist `LZZFREIB` maßgeblich. Mit der aktuellen Doku hätte ein Freibetrag keine Wirkung. | Umbenennen in `taxAllowanceCents` „Freibetrag lt. ELStAM für den gewählten `payPeriod`“ → `LZZFREIB` (und `JFREIB` = Jahreswert); oder zwei Felder `monthlyTaxAllowanceCents`/`annualTaxAllowanceCents`. |
| S2 | `NetSalaryRequest.age` | Für `ALTER1`/`AJAHR` (Altersentlastungsbetrag), Kinderlosenzuschlag (monatsgenau ab 23, Jahrgänge vor 1940) wird das **Geburtsjahr** (besser Geburtsmonat) benötigt. | Feld `birthYear` (int32, 1900–2015) und optional `birthMonth`; `age` deprecaten oder nur Fallback. |
| S3 | Rechtskreis RV/AV bis 2024 | `federalState = BE` lässt Ost/West offen; außerdem kann Beschäftigungsort ≠ Wohnort sein. | Optionales Feld `pensionLegalArea: [WEST, EAST]`, Default aus `federalState` (BE → WEST). |
| S4 | `HealthInsurance.privateMonthlyCarePremiumCents` | Ohne PV-Anteil keine getrennte Deckelung der Höchstzuschüsse KV/PV (§ 257 SGB V / § 61 SGB XI). | Bei `PRIVATE` + `employerSubsidy` Pflichtfeld (oder `privateMonthlyHealthPremiumCents` + `privateMonthlyCarePremiumCents` statt Gesamtbetrag). Optional Feld `privateBasicPremiumCents` für `PKPV`. |
| S5 | `SocialInsuranceBreakdown` / `EmployerCosts` bei PKV | `healthCents` „Eigenanteil nach Zuschuss“ vermischt Prämie und Zuschuss. | Eigene Felder `privatePremiumCents`, `employerSubsidyHealthCents`, `employerSubsidyCareCents`. |
| S6 | Minijob | Kein Feld für AG-Pauschsteuer und Minijob-Pauschalen. | `EmployerCosts.flatRateTaxCents`; `employmentType` auch in `CurvePointAmounts`. |
| S7 | `YearParameters` | Fehlende Rechengrößen für UI/Prüfung: PV-AN/AG-Satz (inkl. Sachsen), Kinderabschlag, Faktor F, Geringfügigkeitsgrenze vs. Untergrenze Übergangsbereich, Minijob-Pauschalen, PKV-Höchstzuschüsse, JAEG, Ø-ZB-Herkunft, Gültigkeitszeitraum (`validFrom`/`validTo`), `provisional`-Flag je Wert. | Schema erweitern: `careEmployeeRatePercent`, `careEmployerRatePercent`, `careSaxonyEmployeeRatePercent`, `careSaxonyEmployerRatePercent`, `careChildDiscountPercent`, `transitionFactorF`, `minijobFlatRateHealthPercent`, `minijobFlatRatePensionPercent`, `minijobFlatRateTaxPercent`, `maxEmployerSubsidyHealthCents`, `maxEmployerSubsidyCareCents`, `compulsoryInsuranceLimitYearlyCents`, `validFrom`, `validTo`, `provisionalFields: string[]`. |
| S8 | `NetSalaryRequest.childrenUnder25` / `parent` | Widerspruch möglich (`childrenUnder25 > 0`, `parent = false`). | Doku: `parent` wird bei `childrenUnder25 > 0` implizit `true`; oder `parent` → `hasChildren` mit Validierung. |
| S9 | `NetSalaryRequest.factor` | Nur bei Steuerklasse IV zulässig – nicht im Schema ausgedrückt. | Beschreibung ergänzen + fachliche Validierung (400). |
| S10 | `NetSalaryResult.netCents` / `payoutCents` | Definition widerspricht `docs/architecture/overview.md` (Sachbezug); PKV-Fall „siehe Doku“ ohne Doku. | Präzise Formeln in die Beschreibung aufnehmen (siehe Offener Punkt 13). |
| S11 | `NetSalaryCurveRequest` | „maximal 1000 Punkte“ ist nur Text; UI braucht ≤ 300. | Fachliche Validierung `(to − from)/step + 1 ≤ 1000` → 400; Kurvenpunkte zusätzlich `employmentType`. |
| S12 | Warnungen | `warnings` ist freier Text. | Strukturierte Warnungen `{code, message}` mit Codes z. B. `PROVISIONAL_PARAMETERS`, `PKV_BELOW_JAEG`, `LEGAL_AREA_ASSUMED`, `PARENT_IMPLIED`. |
| S13 | `HealthInsurance.additionalContributionRatePercent` | Für `PRIVATE` sinnlos; bei GKV „fehlt → Ø-ZB“ ok. | Beschreibung: bei PRIVATE ignoriert. |
| S14 | `NetSalaryRequest` | Kein Feld für **RV-Befreiung Minijob** getrennt von `pensionInsured` (bei regulär Beschäftigten bedeutet `false` z. B. Versorgungswerk). | Ausreichend für v1; Doku ergänzen: bei Minijob = Befreiung nach § 6 Abs. 1b SGB VI. |
| S15 | `YearInfo` | Kein Hinweis auf vorläufige SV-Werte. | `parametersProvisional: boolean`. |

## 5. Risiken

| Risiko | Wahrscheinlichkeit | Auswirkung | Gegenmaßnahme |
|---|---|---|---|
| PNOG/EStReformG ändern 2027-Werte kurzfristig | hoch | falsche 2027-Ergebnisse | `provisional`-Kennzeichnung, Warnung, Review-Termin Januar 2027 |
| Spiegel-PAP-XML (2020–2023) inhaltlich abweichend | gering | Steuerabweichungen | Referenzfälle gegen BMF-Rechner (Task QA) |
| Rundungs-Lesart BVV (Punkt 3.1/3.2) | mittel | 1-Cent-Differenzen | Abgleich mit Krankenkassen-Rechnern, Entscheidung dokumentieren |
| Fehlende PAPs 2023b/2024 bleiben unauffindbar | mittel | Lücke 18 Monate | 422 sauber ausweisen; ggf. eigene Prüfung über BMF-Prüftabellen nicht zulässig (keine Handformeln) |
