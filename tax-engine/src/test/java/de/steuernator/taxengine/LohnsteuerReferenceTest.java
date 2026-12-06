package de.steuernator.taxengine;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Referenzwerte für die generierten PAP-Klassen.
 *
 * <p><b>Herkunft der Erwartungswerte:</b> unabhängig von den PAP-XML-Dateien nachgerechnet mit
 * {@code tax-engine/src/test/python/lohnsteuer_reference.py} aus
 * <ul>
 *   <li>Tarifformel § 32a EStG des jeweiligen Jahres (Grundfreibetrag, Zonen, Koeffizienten),</li>
 *   <li>Arbeitnehmer-Pauschbetrag (1.000 € bis 05/2022, 1.200 € ab 06/2022, 1.230 € ab 2023) und
 *       Sonderausgaben-Pauschbetrag 36 €,</li>
 *   <li>Vorsorgepauschale § 39b Abs. 2 Satz 5 Nr. 3 EStG: Teilbetrag RV (9,3 % × Übergangsanteil
 *       80/84/88/100 % bis BBG RV), Teilbetrag KV (7,0 % + KVZ/2) und PV (AN-Anteil + Kinderlosenzuschlag)
 *       bis BBG KV, Mindestvorsorgepauschale 12 % max. 1.900 € (bis 2025) bzw. ab 2026 Vergleich mit
 *       RV + min(AV + KV + PV; 1.900 €),</li>
 *   <li>Solidaritätszuschlag 5,5 % mit Freigrenze (972 € 2020, 16.956 € 2021/22, 17.543 € 2023,
 *       19.950 € 2025, 20.350 € 2026) und Milderungszone (20 % bzw. 11,9 % des übersteigenden Betrags),</li>
 *   <li>Rundungen wie im PAP beschrieben (Vorsorgepauschale auf volle Euro aufrunden, zvE und Steuer
 *       abrunden, Monatswert = Jahreswert / 12 auf Cent abgerundet).</li>
 * </ul>
 * Fallannahmen: Steuerklasse I, keine Kinderfreibeträge, kinderlos (PVZ=1), gesetzlich kranken- und
 * rentenversichert (KRV=0, PKV=0), kirchensteuerpflichtig (R=1, damit BK befüllt wird), KVZ = jeweils
 * durchschnittlicher Zusatzbeitrag (2020: 1,1; 2021/2022: 1,3; 2023: 1,6; 2025: 2,5; 2026: 2,9).
 *
 * <p>Alle Werte stimmen centgenau mit der unabhängigen Nachrechnung überein, sind aber <b>nicht</b> gegen
 * die amtliche BMF-Schnittstelle bzw. die BMF-Prüftabellen abgeglichen – daher
 * {@code @Tag("unverified-reference")}.
 *
 * <p><b>QA-Nachtrag 04.12.2026:</b> Drei Werte sind inzwischen über die BMF-Schnittstelle bestätigt
 * (siehe {@link BmfReferenceTest}): 2025 Monat 4.500 € = 662,75 €, 2026 Monat 4.500 € = 650,16 € und
 * 2026 Jahr 54.000 € = 7.802 €. Für 2020–2023 bietet das BMF keine Schnittstelle mehr an; diese Werte bleiben
 * unverifiziert.
 *
 * <p>Beispiel-Herleitung 2026, Jahresarbeitslohn 54.000 € (= 4.500 €/Monat):
 * <pre>
 *   RV:    54.000 × 9,3 %                              = 5.022,00
 *   KV/PV: 54.000 × (7,0 % + 2,9 %/2 + 1,8 % + 0,6 %)  = 5.859,00   (54.000 &lt; BBG KV 69.750)
 *   AV-Vergleich: 5.022 + min(702 + 5.859; 1.900) = 6.922 &lt; 10.881 → keine Wirkung
 *   Vorsorgepauschale (aufgerundet)                     = 10.881
 *   zvE = 54.000 − 1.230 − 36 − 10.881                  = 41.853
 *   z = (41.853 − 17.799) / 10.000 = 2,4054
 *   ESt = (173,10 × z + 2.397) × z + 1.034,87           = 7.802 (abgerundet)
 *   Monat: 7.802 / 12 = 650,1666 → 650,16 €; Soli 0 (7.802 &lt; Freigrenze 20.350)
 * </pre>
 * Hinweis: Der in der Aufgabenstellung genannte Plausibilitätsanker „ca. 620–635 €“ ergibt sich nur, wenn
 * der AV-Beitrag (702 €) zusätzlich voll als Vorsorgepauschale abgezogen wird (zvE 41.151 → 7.576 € =
 * 631,33 €/Monat). Nach PAP 2026 (Methode MVSPHB) wirkt der AV-Teilbetrag nur über die Höchstbetragsprüfung
 * mit 1.900 €, die hier nicht greift. Erwartet wird daher 650,16 €.
 */
@Tag("unverified-reference")
class LohnsteuerReferenceTest {

    private final LohnsteuerEngine engine = new LohnsteuerEngine();

    private static Map<String, Object> inputs(int lzz, long re4Cents, String kvz) {
        Map<String, Object> in = new HashMap<>();
        in.put("LZZ", lzz);
        in.put("RE4", re4Cents);
        in.put("STKL", 1);
        in.put("ZKF", 0);
        in.put("KVZ", new BigDecimal(kvz));
        in.put("PVZ", 1);
        in.put("KRV", 0);
        in.put("PKV", 0);
        in.put("R", 1);
        return in;
    }

    private void assertYear(String period, String kvz, long re4Euro, long expectedLstEuro, long expectedSoliCents) {
        LohnsteuerResult r = engine.calculate(YearMonth.parse(period), inputs(1, re4Euro * 100, kvz));
        String label = period + " Jahresarbeitslohn " + re4Euro;
        assertThat(r.incomeTaxCents()).as(label + " LSTLZZ").isEqualTo(expectedLstEuro * 100);
        assertThat(r.solidaritySurchargeCents()).as(label + " SOLZLZZ").isEqualTo(expectedSoliCents);
        assertThat(r.churchTaxBaseCents()).as(label + " BK").isEqualTo(expectedLstEuro * 100);
    }

    private void assertMonth(String period, String kvz, long expectedLstCents) {
        LohnsteuerResult r = engine.calculate(YearMonth.parse(period), inputs(2, 450000, kvz));
        assertThat(r.incomeTaxCents()).as(period + " LSTLZZ").isEqualTo(expectedLstCents);
        assertThat(r.solidaritySurchargeCents()).as(period + " SOLZLZZ").isEqualTo(period.startsWith("2020") ? 4511 : 0);
        assertThat(r.churchTaxBaseCents()).as(period + " BK").isEqualTo(expectedLstCents);
    }

    /**
     * 54.000 €/Jahr. Vorsorgepauschale / zvE / ESt laut Nachrechnung:
     * 2020 9.054 / 43.910 / 9.844 (Soli 541,42: 5,5 % < 20 % × (9.844 − 972));
     * 2021 9.308 / 43.656 / 9.623; 2022 bis Mai 9.563 / 43.401 / 9.437;
     * 2022 ab Juni 9.563 / 43.201 / 9.297; 2023 10.247 / 42.487 / 8.666;
     * 2025 10.773 / 41.961 / 7.953; 2026 10.881 / 41.853 / 7.802.
     */
    @Test
    void annual54000() {
        assertYear("2020-06", "1.1", 54000, 9844, 54142);
        assertYear("2021-06", "1.3", 54000, 9623, 0);
        assertYear("2022-05", "1.3", 54000, 9437, 0);
        assertYear("2022-06", "1.3", 54000, 9297, 0);
        assertYear("2023-06", "1.6", 54000, 8666, 0);
        assertYear("2025-06", "2.5", 54000, 7953, 0);
        assertYear("2026-06", "2.9", 54000, 7802, 0);
    }

    /** 4.500 €/Monat = 54.000 €/Jahr; Monatswert = Jahressteuer / 12, auf Cent abgerundet. */
    @Test
    void monthly4500() {
        assertMonth("2020-01", "1.1", 82033);
        assertMonth("2021-01", "1.3", 80191);
        assertMonth("2022-05", "1.3", 78641);
        assertMonth("2022-06", "1.3", 77475);
        assertMonth("2023-06", "1.6", 72216);
        assertMonth("2025-01", "2.5", 66275);
        assertMonth("2026-01", "2.9", 65016);
    }

    /** 30.000 €/Jahr (Progressionszone 2), kein Soli. */
    @Test
    void annual30000() {
        assertYear("2020-06", "1.1", 30000, 3413, 18771);
        assertYear("2021-06", "1.3", 30000, 3288, 0);
        assertYear("2022-05", "1.3", 30000, 3186, 0);
        assertYear("2022-06", "1.3", 30000, 3062, 0);
        assertYear("2023-06", "1.6", 30000, 2750, 0);
        assertYear("2025-06", "2.5", 30000, 2336, 0);
        assertYear("2026-06", "2.9", 30000, 2248, 0);
    }

    /** 90.000 €/Jahr: über BBG KV (Deckelung KV/PV), Soli in der Milderungszone (2021–2023). */
    @Test
    void annual90000() {
        assertYear("2020-06", "1.1", 90000, 23610, 129855);
        assertYear("2021-06", "1.3", 90000, 23134, 73518);
        assertYear("2022-05", "1.3", 90000, 22867, 70340);
        assertYear("2022-06", "1.3", 90000, 22714, 68520);
        assertYear("2023-06", "1.6", 90000, 21441, 46386);
        assertYear("2025-06", "2.5", 90000, 19882, 0);
        assertYear("2026-06", "2.9", 90000, 19438, 0);
    }

    /** 150.000 €/Jahr: über BBG RV, 42-%-Zone, voller Soli 5,5 %. */
    @Test
    void annual150000() {
        assertYear("2020-06", "1.1", 150000, 48810, 268455);
        assertYear("2021-06", "1.3", 150000, 48334, 265837);
        assertYear("2022-05", "1.3", 150000, 48067, 264368);
        assertYear("2022-06", "1.3", 150000, 47914, 263527);
        assertYear("2023-06", "1.6", 150000, 46641, 256525);
        assertYear("2025-06", "2.5", 150000, 44824, 246532);
        assertYear("2026-06", "2.9", 150000, 44193, 243061);
    }
}
