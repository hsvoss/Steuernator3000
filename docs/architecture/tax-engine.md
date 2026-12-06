# Tax Engine: Lohnsteuer aus dem BMF-PAP

Lohnsteuer (`LSTLZZ`), Solidaritätszuschlag (`SOLZLZZ`) und die Bemessungsgrundlage der Kirchensteuer
(`BK`) werden **ausschließlich** aus dem offiziellen XML-Pseudocode des BMF-Programmablaufplans (PAP)
berechnet. Der XML-Pseudocode wird beim Build in Java übersetzt; Steuerformeln werden nie von Hand
geschrieben (siehe [ADR 0002](adr/0002-lohnsteuer-aus-bmf-pap-generiert.md)).

## Aufbau

```
pap-codegen/                         Generator (nur JDK, javax.xml DOM)
  PapParser      XML  -> PapModel    (prüft Elemente/Attribute, toleriert BOM, <script/>, "defaul")
  JavaEmitter    PapModel -> Java    (Ausdrücke werden wörtlich übernommen)
  PapCodegen     CLI: PapCodegen <inputDir> <outputDir> <package>

tax-engine/
  src/main/pap/*.xml                 unveränderte BMF-Pseudocodes (+ README mit Gültigkeiten/Quellen)
  src/main/java/de/steuernator/taxengine/
    LohnsteuerEngine                 öffentliche Fassade (Vertrag mit payroll-core)
    LohnsteuerResult                 unveränderliches Ergebnis (Cent)
    PapRegistry, PapVersion          YearMonth -> PAP-Version
    PapNotAvailableException         kein PAP für den Zeitraum (API: 422 PAP_NOT_AVAILABLE)
    pap/Pap                          Schnittstelle aller generierten Klassen
    pap/PapValues                    Typkonvertierung für Pap.setInput
  build/generated/sources/pap/java/main/de/steuernator/taxengine/pap/generated/
    Lohnsteuer2020 … Lohnsteuer2026  generiert, je XML eine Klasse (Klassenname = Dateiname)
    GeneratedPaps                    generierte Fabrik (Klassenname -> Konstruktor), keine Reflection
  src/test/python/lohnsteuer_reference.py   unabhängige Nachrechnung der Referenzwerte
```

## Öffentliche API (Vertrag)

```java
LohnsteuerEngine engine = new LohnsteuerEngine();        // Standard-Registry
engine.isAvailable(YearMonth.of(2024, 3));               // false
engine.versions();                                       // List<PapVersion>, chronologisch

Map<String, Object> in = new HashMap<>();
in.put("LZZ", 2);                      // 1 Jahr, 2 Monat, 3 Woche, 4 Tag
in.put("RE4", 450000L);                // Cent
in.put("STKL", 1);
in.put("KVZ", new BigDecimal("2.9"));  // voller Zusatzbeitragssatz in %
in.put("PVZ", 1);                      // Kinderlosenzuschlag
in.put("R", 1);                        // Religion != 0, sonst bleibt BK = 0!
LohnsteuerResult r = engine.calculate(YearMonth.of(2026, 3), in);
r.incomeTaxCents();            // LSTLZZ  = 65016
r.solidaritySurchargeCents();  // SOLZLZZ = 0
r.churchTaxBaseCents();        // BK      = 65016
r.papName();                   // "Lohnsteuer2026" (PAP/@name aus dem XML)
r.rawOutputs();                // alle Ausgaben, z. B. STS, SOLZS, BKS (sonstige Bezüge)
```

Regeln der Fassade:

* Eingaben tragen die **Original-PAP-Namen**. Nicht gesetzte Eingaben behalten den PAP-Default.
* Werte werden in den deklarierten Typ konvertiert (`int`, `double`, `BigDecimal`; akzeptiert
  `Integer`, `Long`, `BigDecimal`, `Double`, Zahl als `String`). Verlustbehaftete `int`-Konvertierung
  (z. B. `1.5` für `STKL`) → `IllegalArgumentException`.
* Kennt die PAP-Version eine Eingabe nicht (z. B. `PVA` vor 2025, `ALV`/`PKPVAGZ` vor 2026), wird sie
  ignoriert, **wenn ihr Wert `null`/0 ist**; sonst `IllegalArgumentException` mit Name und Wert.
  So kann `payroll-core` immer denselben Eingabesatz übergeben.
* Kein PAP für den Zeitraum → `PapNotAvailableException` (RuntimeException, `period()`, `papName()`).
* Pro Aufruf wird eine neue PAP-Instanz erzeugt → threadsicher.
* `BK` wird vom PAP nur bei `R > 0` befüllt. `BK` berücksichtigt Kinderfreibeträge (`ZKF`), `LSTLZZ` nicht.

## PAP-Versionen

| Zeitraum | Version (Klasse) | verfügbar |
|---|---|---|
| 01–12/2020 | `Lohnsteuer2020` | ja |
| 01–12/2021 | `Lohnsteuer2021` | ja |
| 01–05/2022 | `Lohnsteuer2022BisMai` | ja |
| 06–12/2022 | `Lohnsteuer2022AbJuni` | ja |
| 01–06/2023 | `Lohnsteuer2023BisJuni` | ja |
| 07–12/2023 | `Lohnsteuer2023AbJuli` | nein |
| 01–11/2024 | `Lohnsteuer2024` | nein |
| 12/2024 | `Lohnsteuer2024Dezember` | nein |
| 01–12/2025 | `Lohnsteuer2025` | ja |
| 01–12/2026 | `Lohnsteuer2026` | ja |
| 01–12/2027 | `Lohnsteuer2027` | nein |

Vor 2020 und nach 2027 gibt es keinen Eintrag (`find` liefert `Optional.empty()`, `calculate` wirft
ebenfalls `PapNotAvailableException`).

## Wie der Codegenerator arbeitet

1. **Parsen (DOM).** `PapParser` liest die Datei als Bytes, entfernt ein UTF-8-BOM und parst mit
   abgeschalteten DTDs. Unterstützt werden alle in den PAPs 2020–2026 vorkommenden Konstrukte
   (per Skript über alle Dateien ermittelt):
   `PAP(name, version, versionNummer)`, `VARIABLES`, `INPUTS/INPUT(name, type, default, regex_test,
   regex_transform)`, `OUTPUTS(type=STANDARD|DBA)/OUTPUT`, `INTERNALS/INTERNAL`,
   `CONSTANTS/CONSTANT(name, type, value)` inkl. `BigDecimal[]`, `METHODS`, `MAIN`, `METHOD(name)`,
   `EXECUTE(method)`, `EVAL(exec)`, `IF(expr)/THEN/ELSE`. Typen: `int`, `double`, `BigDecimal`,
   `BigDecimal[]` (zusätzlich `long`). Unbekannte Elemente/Attribute brechen den Build ab.
2. **Tolerierte Eigenheiten der Originaldateien:** leeres `<script/>` (Lohnsteuer2022BisMai.xml),
   Tippfehler `defaul="0"` (Lohnsteuer2026.xml, `VJAHR`), Eingaben ohne `default` (alte PAPs,
   z. B. `ZKF`, `R`): Java-Nullwert, für `BigDecimal` abweichend `BigDecimal.ZERO` statt `null`
   (sonst NullPointerException, wenn ein Aufrufer die Eingabe nicht setzt).
3. **Emittieren.** Je XML eine Klasse `implements Pap` mit
   * Konstanten (`private static final`), Ein-/Ausgaben/Interna als Felder mit XML-Default,
   * BMF-Stil-Settern/-Gettern (`setRe4(BigDecimal)`, `getLstlzz()`),
   * generischem `setInput`/`getOutput` (switch über den Namen, `int`-Ausgaben als `BigDecimal`),
   * `calculate()` = `MAIN`, je `METHOD` eine private Methode.
   `EVAL`-, `IF`-, Konstanten- und Default-Ausdrücke sind bereits Java-Syntax und werden **wörtlich**
   übernommen (nur Leerraum normalisiert, fehlendes `;` ergänzt). XML-Kommentare werden als
   Javadoc/Zeilenkommentare übernommen. Die deprecated `BigDecimal.ROUND_*`-Konstanten der PAPs sind
   per `@SuppressWarnings("deprecation")` erlaubt.
4. **Fabrik.** `GeneratedPaps` bildet Klassenname → `Supplier<Pap>` (Methodenreferenzen, keine
   Reflection). `PapRegistry` prüft beim Start, dass jede verfügbare Version eine Klasse hat.

Generierter Code und Generator sind Java-11-Sprachniveau (CLAUDE.md Regel 8).

## Gradle

`tax-engine/build.gradle.kts` registriert den Task `generatePap` (`JavaExec`, Klassenpfad aus
`:pap-codegen`). Eingaben: `src/main/pap/*.xml` (relativ), Paketname; Ausgabe:
`build/generated/sources/pap/java/main` (wird vor jedem Lauf geleert, damit umbenannte PAPs keine
Altklassen hinterlassen). Das Verzeichnis ist Quellverzeichnis von `main`, `compileJava` hängt von
`generatePap` ab. Up-to-date-Prüfung und Build-Cache greifen, solange sich weder XML noch Generator ändern.

```bash
./gradlew :pap-codegen:test :tax-engine:test
./gradlew :tax-engine:test --tests '*ReferenceTest'        # Referenzwerte
```

Ohne Gradle (Agenten-Sandbox, nur JDK 11):

```bash
javac --release 11 -d /tmp/cg $(find pap-codegen/src/main -name '*.java')
java -cp /tmp/cg de.steuernator.papcodegen.PapCodegen tax-engine/src/main/pap /tmp/gen de.steuernator.taxengine.pap.generated
javac --release 11 -d /tmp/te $(find tax-engine/src/main/java /tmp/gen -name '*.java')
```

## Neuen PAP hinzufügen

1. XML von `https://www.bmf-steuerrechner.de/interface/pseudocodes.xhtml` unverändert als
   `tax-engine/src/main/pap/Lohnsteuer<Jahr>[Variante].xml` ablegen. Der Dateiname bestimmt den
   Klassennamen.
2. `./gradlew :tax-engine:compileJava` – bricht der Generator mit „Nicht unterstütztes Element/Attribut“
   ab, enthält der neue PAP ein neues Konstrukt: Parser/Emitter in `pap-codegen` erweitern und einen
   Test mit einer kleinen XML ergänzen. Niemals das BMF-XML „reparieren“.
3. In `PapRegistry.standard()` den Eintrag von `missing(...)` auf `available(...)` umstellen bzw.
   neu eintragen (Gültigkeitszeitraum lt. BMF-Schreiben).
4. Referenzfälle ergänzen: `lohnsteuer_reference.py` um die Jahresparameter (§ 32a-Tarif,
   Pauschbeträge, BBG, Beitragssätze, Soli-Freigrenze) erweitern, Werte in `LohnsteuerReferenceTest`
   übernehmen; besser zusätzlich amtlich gegen die BMF-Schnittstelle/Prüftabelle abgleichen und dann
   das Tag `unverified-reference` entfernen.
5. Tabellen in `tax-engine/src/main/pap/README.md` und oben aktualisieren.

## Verifikation (Stand 04.12.2026)

Alle 7 PAP-Klassen kompilieren mit `--release 11` ohne Warnungen. Für StKl I, kinderlos, gesetzlich
versichert stimmen die Ergebnisse für 30.000 / 54.000 / 90.000 / 150.000 € Jahresarbeitslohn in allen
sieben Versionen centgenau mit der unabhängigen Python-Nachrechnung überein (Lohnsteuer und Soli inkl.
Milderungszone). Ein amtlicher Abgleich mit der BMF-Schnittstelle steht noch aus.

| Zeitraum | KVZ | LSTLZZ (4.500 €/Monat) | SOLZLZZ | BK |
|---|---|---|---|---|
| 2020 | 1,1 | 820,33 € | 45,11 € | 820,33 € |
| 2021 | 1,3 | 801,91 € | 0 | 801,91 € |
| 01–05/2022 | 1,3 | 786,41 € | 0 | 786,41 € |
| 06–12/2022 | 1,3 | 774,75 € | 0 | 774,75 € |
| 01–06/2023 | 1,6 | 722,16 € | 0 | 722,16 € |
| 2025 | 2,5 | 662,75 € | 0 | 662,75 € |
| 2026 | 2,9 | 650,16 € | 0 | 650,16 € |
