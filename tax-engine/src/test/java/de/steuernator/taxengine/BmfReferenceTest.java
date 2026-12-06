package de.steuernator.taxengine;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Amtlicher Abgleich: Lohnsteuer, Soli und KiSt-Bemessungsgrundlage gegen die externe
 * Programmierschnittstelle des BMF-Lohnsteuerrechners.
 *
 * <p>Die Erwartungswerte liegen unter {@code src/test/resources/bmf-reference/<jahr>.csv} und stammen
 * unverändert aus Antworten der BMF-Schnittstelle (Abruf siehe Kopfkommentar der CSV bzw.
 * {@code tools/bmf-reference/fetch.py}). Format: {@code id;period;inputs;LSTLZZ;SOLZLZZ;BK;fetched}; die
 * Spalte {@code inputs} enthält die PAP-Eingaben exakt so, wie sie an das BMF übergeben wurden
 * ({@code NAME=WERT&...}); nicht genannte Eingaben haben dort wie hier den PAP-Standardwert.
 *
 * <p>Ein Fehlschlag bedeutet: die generierte PAP-Klasse rechnet anders als das BMF. Dann niemals die CSV
 * anpassen, sondern PAP-XML bzw. Generator prüfen.
 */
@Tag("bmf-verified")
class BmfReferenceTest {

    /**
     * Die BMF-Schnittstelle bietet nur die beiden aktuellen Jahre an (Stand 12/2026: 2025, 2026; ältere Jahre →
     * „Das von Ihnen angegebene Jahr steht zur Berechnung nicht zur Verfügung“). Für 2020–2023 gibt es daher
     * keine amtlichen Fälle aus der Schnittstelle (siehe docs/testing/teststrategie.md).
     */
    private static final String[] FILES = {"2025", "2026"};

    private final LohnsteuerEngine engine = new LohnsteuerEngine();

    @Test
    void allOfficialCasesMatchCentExactly() throws IOException {
        List<String> mismatches = new ArrayList<>();
        int checked = 0;
        for (String year : FILES) {
            for (Case c : load("/bmf-reference/" + year + ".csv")) {
                LohnsteuerResult r = engine.calculate(c.period, c.inputs);
                checked++;
                if (r.incomeTaxCents() != c.lstlzz || r.solidaritySurchargeCents() != c.solzlzz
                        || r.churchTaxBaseCents() != c.bk) {
                    mismatches.add(c.id + " (" + c.rawInputs + "): BMF LSTLZZ/SOLZLZZ/BK = " + c.lstlzz + "/"
                            + c.solzlzz + "/" + c.bk + ", tax-engine = " + r.incomeTaxCents() + "/"
                            + r.solidaritySurchargeCents() + "/" + r.churchTaxBaseCents() + " [" + r.papName() + "]");
                }
            }
        }
        assertThat(checked).as("Anzahl amtlicher Referenzfälle").isGreaterThan(0);
        assertThat(mismatches).as("Abweichungen zur BMF-Schnittstelle").isEmpty();
    }

    @Test
    void everyCsvHasAtLeastOneCaseAndUsesTheRightPapYear() throws IOException {
        for (String year : FILES) {
            List<Case> cases = load("/bmf-reference/" + year + ".csv");
            assertThat(cases).as(year + ".csv").isNotEmpty();
            for (Case c : cases) {
                assertThat(c.period.getYear()).as(c.id + " Zeitraum passt zur Datei").isEqualTo(Integer.parseInt(year));
                assertThat(engine.isAvailable(c.period)).as(c.id + " PAP vorhanden").isTrue();
            }
        }
    }

    // ---- CSV ------------------------------------------------------------------------------------------

    static final class Case {
        final String id;
        final YearMonth period;
        final String rawInputs;
        final Map<String, Object> inputs;
        final long lstlzz;
        final long solzlzz;
        final long bk;

        Case(String id, YearMonth period, String rawInputs, Map<String, Object> inputs, long lstlzz, long solzlzz,
             long bk) {
            this.id = id;
            this.period = period;
            this.rawInputs = rawInputs;
            this.inputs = inputs;
            this.lstlzz = lstlzz;
            this.solzlzz = solzlzz;
            this.bk = bk;
        }
    }

    static List<Case> load(String resource) throws IOException {
        InputStream in = BmfReferenceTest.class.getResourceAsStream(resource);
        if (in == null) {
            throw new IOException("Ressource fehlt: " + resource);
        }
        List<Case> cases = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            boolean header = true;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (header) {
                    if (!line.startsWith("id;period;inputs;LSTLZZ;SOLZLZZ;BK")) {
                        throw new IOException(resource + ": unerwarteter Kopf: " + line);
                    }
                    header = false;
                    continue;
                }
                String[] f = line.split(";", -1);
                if (f.length < 6) {
                    throw new IOException(resource + ": zu wenige Spalten: " + line);
                }
                Map<String, Object> inputs = new LinkedHashMap<>();
                for (String kv : f[2].split("&")) {
                    int eq = kv.indexOf('=');
                    if (eq <= 0) {
                        throw new IOException(resource + ": ungültige Eingabe '" + kv + "' in " + f[0]);
                    }
                    // BigDecimal aus dem Text: PapValues konvertiert verlustfrei in int/double/BigDecimal
                    inputs.put(kv.substring(0, eq), new BigDecimal(kv.substring(eq + 1)));
                }
                cases.add(new Case(f[0], YearMonth.parse(f[1]), f[2], inputs, Long.parseLong(f[3]),
                        Long.parseLong(f[4]), Long.parseLong(f[5])));
            }
        }
        return cases;
    }
}
