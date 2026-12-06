# BMF-Programmablaufpläne (XML-Pseudocode)

Diese Dateien sind die unveränderten XML-Pseudocodes der Programmablaufpläne für die maschinelle
Berechnung der Lohnsteuer (§ 39b Abs. 6 EStG). Aus ihnen erzeugt `pap-codegen` beim Build Java-Klassen.

| Datei | PAP-Name im XML | Gültig (Lohnzahlungszeitraum) | Stand | Quelle |
|---|---|---|---|---|
| `Lohnsteuer2020.xml` | Lohnsteuer2020Big | 01–12/2020 | 2019-11-29 | Spiegel github.com/taxcalcs/taxxmls |
| `Lohnsteuer2021.xml` | Lohnsteuer2021Big | 01–12/2021 | 2020-11-03 | Spiegel github.com/taxcalcs/taxxmls |
| `Lohnsteuer2022BisMai.xml` | Lohnsteuer2022Big | 01–05/2022 | 2021-11-09 | Spiegel github.com/taxcalcs/taxxmls |
| `Lohnsteuer2022AbJuni.xml` | Lohnsteuer2022MaiBig | 06–12/2022 (Steuerentlastungsgesetz 2022) | 2022-05-02 | Spiegel github.com/taxcalcs/taxxmls |
| `Lohnsteuer2023BisJuni.xml` | Lohnsteuer2023Big | 01–06/2023 | 2023-01-04 | Spiegel github.com/taxcalcs/taxxmls |
| `Lohnsteuer2025.xml` | Lohnsteuer2025 | 01–12/2025 | 2025-09-17 | bmf-steuerrechner.de (offiziell) |
| `Lohnsteuer2026.xml` | Lohnsteuer2026 | 01–12/2026 | 2025-10-23 | bmf-steuerrechner.de (offiziell) |

## Fehlende PAPs (Stand 04.12.2026)

| Zeitraum | PAP | Status |
|---|---|---|
| 07–12/2023 | Lohnsteuer2023AbJuli | Vom BMF nicht mehr veröffentlicht, kein verlässlicher Spiegel gefunden |
| 01–11/2024 | Lohnsteuer2024 | dto. |
| 12/2024 | Lohnsteuer2024Dezember | dto. |
| 2027 | Lohnsteuer2027 | Nur Entwurf (PDF); XML erscheint i. d. R. im November/Dezember des Vorjahres |

Für diese Zeiträume liefert die API `422 PAP_NOT_AVAILABLE`.

## Neuen PAP hinzufügen

1. XML unter `https://www.bmf-steuerrechner.de/interface/pseudocodes.xhtml` herunterladen
   (oder aus dem BMF-Archiv/Spiegel) und hier ablegen, Dateiname `Lohnsteuer<Jahr>[Variante].xml`.
2. Gültigkeitszeitraum in `PapRegistry` (tax-engine) eintragen.
3. Amtliche Referenzfälle erzeugen: `python3 tools/bmf-reference/fetch.py --code <CODE> --years <Jahr>` (Jahr vorher
   in `fetch.py` eintragen, Eingabe-Semantik gegen die `<INPUT>`-Kommentare prüfen) und das Jahr in
   `BmfReferenceTest.FILES` ergänzen (siehe `docs/testing/teststrategie.md`, Abschnitt 3.2).
4. `./gradlew :tax-engine:test` – die Referenzfälle des Jahres müssen grün sein.
5. Tabelle oben ergänzen.

Hinweis: Die Spiegel-Dateien stammen aus einem öffentlichen GitHub-Repository und wurden nicht
gegen eine Prüfsumme des BMF verifiziert. Die Referenztests (siehe `docs/testing/`) sichern sie ab.
