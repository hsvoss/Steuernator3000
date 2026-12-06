package de.steuernator.taxengine.pap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import de.steuernator.taxengine.pap.generated.GeneratedPaps;
import de.steuernator.taxengine.pap.generated.Lohnsteuer2026;

class GeneratedPapsTest {

    @Test
    void allSevenPapsAreGenerated() {
        assertThat(GeneratedPaps.factories().keySet()).containsExactlyInAnyOrder(
                "Lohnsteuer2020", "Lohnsteuer2021", "Lohnsteuer2022BisMai", "Lohnsteuer2022AbJuni",
                "Lohnsteuer2023BisJuni", "Lohnsteuer2025", "Lohnsteuer2026");
    }

    @Test
    void everyPapRunsWithDefaultsAndExposesCoreOutputs() {
        for (Map.Entry<String, Supplier<Pap>> e : GeneratedPaps.factories().entrySet()) {
            Pap pap = e.getValue().get();
            assertThat(pap.inputNames()).as(e.getKey()).contains("LZZ", "RE4", "STKL", "ZKF", "KVZ", "PKV", "R");
            assertThat(pap.outputNames()).as(e.getKey()).contains("LSTLZZ", "SOLZLZZ", "BK");
            pap.setInput("RE4", 0);
            pap.calculate();
            assertThat(pap.getOutput("LSTLZZ")).as(e.getKey()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    @Test
    void newInstancePerCall() {
        assertThat(GeneratedPaps.create("Lohnsteuer2026")).isNotSameAs(GeneratedPaps.create("Lohnsteuer2026"));
        assertThatThrownBy(() -> GeneratedPaps.create("Lohnsteuer1999"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void typedAccessorsMatchGenericInterface() {
        Lohnsteuer2026 typed = new Lohnsteuer2026();
        typed.setLzz(2);
        typed.setRe4(new BigDecimal("450000"));
        typed.setStkl(1);
        typed.setKvz(new BigDecimal("2.9"));
        typed.setPvz(1);
        typed.setR(1);
        typed.calculate();

        Pap generic = GeneratedPaps.create("Lohnsteuer2026");
        generic.setInput("LZZ", 2);
        generic.setInput("RE4", 450000L);
        generic.setInput("STKL", 1);
        generic.setInput("KVZ", "2.9");
        generic.setInput("PVZ", 1);
        generic.setInput("R", 1);
        generic.calculate();

        assertThat(generic.getOutput("LSTLZZ")).isEqualByComparingTo(typed.getLstlzz());
        assertThat(generic.getOutput("BK")).isEqualByComparingTo(typed.getBk());
        assertThat(generic.papName()).isEqualTo(Lohnsteuer2026.PAP_NAME);
    }

    @Test
    void unknownNamesAreRejected() {
        Pap pap = GeneratedPaps.create("Lohnsteuer2026");
        assertThatThrownBy(() -> pap.setInput("NOPE", 1)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NOPE");
        assertThatThrownBy(() -> pap.getOutput("NOPE")).isInstanceOf(IllegalArgumentException.class);
        // interne Felder sind keine Ausgaben
        assertThatThrownBy(() -> pap.getOutput("ZVE")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void valueConversion() {
        assertThat(PapValues.toInt("A", 3L)).isEqualTo(3);
        assertThat(PapValues.toInt("A", new BigDecimal("3.00"))).isEqualTo(3);
        assertThat(PapValues.toInt("A", 3.0)).isEqualTo(3);
        assertThatThrownBy(() -> PapValues.toInt("A", 3.5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PapValues.toInt("A", 1L << 40)).isInstanceOf(IllegalArgumentException.class);
        assertThat(PapValues.toDouble("f", new BigDecimal("0.875"))).isEqualTo(0.875);
        assertThat(PapValues.toBigDecimal("KVZ", 2.9)).isEqualTo(new BigDecimal("2.9"));
        assertThat(PapValues.toBigDecimal("RE4", BigInteger.TEN)).isEqualTo(BigDecimal.TEN);
        assertThat(PapValues.toBigDecimal("RE4", " 12 ")).isEqualTo(new BigDecimal("12"));
        assertThatThrownBy(() -> PapValues.toBigDecimal("RE4", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PapValues.toBigDecimal("RE4", "abc")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PapValues.toBigDecimal("RE4", Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PapValues.toBigDecimal("RE4", new Object())).isInstanceOf(IllegalArgumentException.class);
        assertThat(PapValues.isZero(null)).isTrue();
        assertThat(PapValues.isZero(0)).isTrue();
        assertThat(PapValues.isZero(new BigDecimal("0.00"))).isTrue();
        assertThat(PapValues.isZero(0.0)).isTrue();
        assertThat(PapValues.isZero(1)).isFalse();
        assertThat(PapValues.isZero("x")).isFalse();
    }
}
