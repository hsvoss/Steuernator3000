package de.steuernator.taxengine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

class LohnsteuerEngineTest {

    private final LohnsteuerEngine engine = new LohnsteuerEngine();

    /** StKl I, Monat, gesetzlich versichert, kinderlos, kirchensteuerpflichtig. */
    static Map<String, Object> monthly(long re4Cents, String kvz) {
        Map<String, Object> in = new HashMap<>();
        in.put("LZZ", 2);
        in.put("RE4", re4Cents);
        in.put("STKL", 1);
        in.put("KVZ", new BigDecimal(kvz));
        in.put("PVZ", 1);
        in.put("KRV", 0);
        in.put("PKV", 0);
        in.put("R", 1);
        return in;
    }

    @Test
    void throwsPapNotAvailableWithPeriod() {
        for (String p : new String[] {"2023-07", "2024-01", "2024-12", "2027-01", "2019-12", "2028-01"}) {
            YearMonth period = YearMonth.parse(p);
            assertThat(engine.isAvailable(period)).as(p).isFalse();
            PapNotAvailableException ex = assertThrows(PapNotAvailableException.class,
                    () -> engine.calculate(period, monthly(450000, "2.9")));
            assertThat(ex.period()).isEqualTo(period);
            assertThat(ex.getMessage()).contains(p);
        }
    }

    @Test
    void versionsListedChronologically() {
        assertThat(engine.versions()).extracting(PapVersion::name).containsExactly(
                "Lohnsteuer2020", "Lohnsteuer2021", "Lohnsteuer2022BisMai", "Lohnsteuer2022AbJuni",
                "Lohnsteuer2023BisJuni", "Lohnsteuer2023AbJuli", "Lohnsteuer2024", "Lohnsteuer2024Dezember",
                "Lohnsteuer2025", "Lohnsteuer2026", "Lohnsteuer2027");
    }

    @Test
    void reportsPapNameFromXml() {
        assertThat(engine.calculate(YearMonth.of(2022, 5), monthly(450000, "1.3")).papName())
                .isEqualTo("Lohnsteuer2022Big");
        assertThat(engine.calculate(YearMonth.of(2022, 6), monthly(450000, "1.3")).papName())
                .isEqualTo("Lohnsteuer2022MaiBig");
        assertThat(engine.calculate(YearMonth.of(2026, 1), monthly(450000, "2.9")).papName())
                .isEqualTo("Lohnsteuer2026");
    }

    @Test
    void unknownInputWithZeroValueIsIgnored() {
        // PVA gibt es erst ab 2025, ALV erst ab 2026
        Map<String, Object> in = monthly(450000, "1.3");
        in.put("PVA", 0);
        in.put("ALV", BigDecimal.ZERO);
        in.put("PKPVAGZ", 0L);
        LohnsteuerResult withExtras = engine.calculate(YearMonth.of(2021, 3), in);
        LohnsteuerResult plain = engine.calculate(YearMonth.of(2021, 3), monthly(450000, "1.3"));
        assertThat(withExtras).isEqualTo(plain);
    }

    @Test
    void unknownInputWithNonZeroValueIsRejected() {
        Map<String, Object> in = monthly(450000, "1.3");
        in.put("PVA", 2);
        assertThatThrownBy(() -> engine.calculate(YearMonth.of(2021, 3), in))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PVA")
                .hasMessageContaining("Lohnsteuer2021Big");

        Map<String, Object> typo = monthly(450000, "2.9");
        typo.put("RE5", 1);
        assertThatThrownBy(() -> engine.calculate(YearMonth.of(2026, 3), typo))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("RE5");
    }

    @Test
    void rejectsNonIntegralValueForIntInput() {
        Map<String, Object> in = monthly(450000, "2.9");
        in.put("STKL", new BigDecimal("1.5"));
        assertThatThrownBy(() -> engine.calculate(YearMonth.of(2026, 3), in))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("STKL");
    }

    @Test
    void acceptsDifferentNumericTypes() {
        Map<String, Object> a = monthly(450000, "2.9");
        Map<String, Object> b = monthly(450000, "2.9");
        b.put("RE4", 450000);                 // Integer
        b.put("KVZ", 2.9);                    // Double
        b.put("STKL", BigDecimal.ONE);        // BigDecimal
        b.put("LZZ", 2L);                     // Long
        assertThat(engine.calculate(YearMonth.of(2026, 3), b))
                .isEqualTo(engine.calculate(YearMonth.of(2026, 3), a));
    }

    @Test
    void resultIsImmutableAndContainsRawOutputs() {
        LohnsteuerResult r = engine.calculate(YearMonth.of(2026, 3), monthly(450000, "2.9"));
        assertThat(r.rawOutputs()).containsKeys("LSTLZZ", "SOLZLZZ", "BK", "STS", "SOLZS", "BKS");
        assertThat(r.rawOutputs().get("LSTLZZ").longValueExact()).isEqualTo(r.incomeTaxCents());
        assertThatThrownBy(() -> r.rawOutputs().put("X", BigDecimal.ONE))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void churchTaxBaseIsZeroWithoutReligion() {
        Map<String, Object> in = monthly(450000, "2.9");
        in.put("R", 0);
        LohnsteuerResult r = engine.calculate(YearMonth.of(2026, 3), in);
        assertThat(r.incomeTaxCents()).isPositive();
        assertThat(r.churchTaxBaseCents()).isZero();
    }

    @Test
    void childAllowanceReducesChurchTaxBaseButNotIncomeTax() {
        LohnsteuerResult without = engine.calculate(YearMonth.of(2026, 3), monthly(450000, "2.9"));
        Map<String, Object> in = monthly(450000, "2.9");
        in.put("ZKF", 1);
        in.put("PVZ", 0);
        LohnsteuerResult with = engine.calculate(YearMonth.of(2026, 3), in);
        assertThat(with.churchTaxBaseCents()).isLessThan(with.incomeTaxCents());
        assertThat(without.churchTaxBaseCents()).isEqualTo(without.incomeTaxCents());
    }

    @Test
    void isThreadSafe() throws Exception {
        LohnsteuerResult expected = engine.calculate(YearMonth.of(2026, 3), monthly(450000, "2.9"));
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<LohnsteuerResult>> futures = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                final long re4 = i % 2 == 0 ? 450000 : 300000;
                futures.add(pool.submit(() -> engine.calculate(YearMonth.of(2026, 3), monthly(re4, "2.9"))));
            }
            for (int i = 0; i < futures.size(); i += 2) {
                assertThat(futures.get(i).get()).isEqualTo(expected);
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
