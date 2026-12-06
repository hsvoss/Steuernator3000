# ADR 0005 – Fachliche Festlegungen für v1

* Status: angenommen (Lead, nach Review von `docs/requirements/offene-punkte.md`)
* Datum: 2026-12-04

| # | Frage | Entscheidung |
|---|---|---|
| 1 | Zeiträume ohne PAP | Komplett `422 PAP_NOT_AVAILABLE`, keine Teilergebnisse. |
| 2 | Vorläufige Werte 2027 | Werte laut `sozialversicherung-rechengroessen.md` verwenden, `provisional` kennzeichnen, Hinweis `PROVISIONAL_PARAMETERS`. (2027 ist ohnehin bis zum PAP 2027 nicht berechenbar.) |
| 3 | Rundung PV-Zuschlag/-Abschlag | Regulär: ein AN-Satz inkl. Zuschlag/Abschlag, eine Rundung. Übergangsbereich: getrennt nach BVV-Wortlaut. Abweichungen in Referenztests dokumentieren. |
| 4 | Übergangsbereich bis 09/2022 | Je Versicherungszweig. |
| 5 | `YEARLY` | Steuer mit `LZZ = 1` auf das Jahresbrutto; SV = Monatsberechnung des gewählten Monats mit Jahresbrutto/12 × 12. Bei unterjährigem Rechtswechsel im Jahr Hinweis `YEARLY_WITH_MIDYEAR_CHANGE`. |
| 6 | Berlin bis 2024 | Rechtskreis West, Hinweis `LEGAL_AREA_ASSUMED`, übersteuerbar mit `pensionLegalArea`. |
| 7 | Netto / Auszahlung | `net = taxableGross − Steuern − SV(AN inkl. PKV-Eigenanteil)`, `payout = net − geldwerter Vorteil`. |
| 8 | Freibetrag | `annualTaxAllowanceCents` → `LZZFREIB` (Monat: /12 aufgerundet) und `JFREIB`. |
| 9 | Alter | `birthYear` (+ `birthMonth`) vorrangig, `age` Fallback, Standard 30. |
| 10 | Kinder ohne Elterneigenschaft | `parent` implizit `true`, Hinweis `PARENT_IMPLIED`. |
| 11 | PKV-Zuschuss | Getrennte Höchstzuschüsse KV/PV; fehlt PV-Anteil bei `employerSubsidy`, 400. PKPV = Gesamtprämie (Basisanteil nicht getrennt, dokumentierte Vereinfachung). |
| 12 | Hinweise | Strukturiert `notices: [{code, message}]`. |
