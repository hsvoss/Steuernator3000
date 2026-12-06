# ADR 0002 – Lohnsteuer aus dem BMF-PAP generieren

* Status: angenommen
* Datum: 2026-12-04

## Kontext
Lohnsteuer, Soli und Kirchensteuer-Bemessungsgrundlage sollen centgenau mit dem BMF übereinstimmen.
Das BMF veröffentlicht den PAP als XML-Pseudocode mit Java-nahen Ausdrücken (`BigDecimal`).

## Entscheidung
Ein eigener Generator (`pap-codegen`, nur JDK) übersetzt jede PAP-XML-Datei beim Build in eine Java-Klasse.
Eine `PapRegistry` ordnet Lohnzahlungszeiträume (`YearMonth`) den PAP-Versionen zu.
Steuerformeln werden nie von Hand nachprogrammiert.

## Alternativen
* Handimplementierung je Jahr: fehleranfällig, nicht nachweisbar centgenau.
* Fremdbibliothek (z. B. taxcalcs): Abhängigkeit von Dritten für Kernlogik, Pflegestand unklar.
* BMF-Schnittstelle zur Laufzeit: laut BMF nur für Tests erlaubt.

## Konsequenzen
* Neuer Steuerjahrgang = XML ablegen + Registry-Eintrag + Referenztests.
* Für Zeiträume ohne verfügbaren PAP (07/2023–12/2024, 2027 vorerst) gibt die API einen fachlichen Fehler zurück.
