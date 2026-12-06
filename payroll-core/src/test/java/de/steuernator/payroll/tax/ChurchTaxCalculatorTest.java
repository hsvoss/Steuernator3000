package de.steuernator.payroll.tax;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.steuernator.payroll.FederalState;

class ChurchTaxCalculatorTest {

    private final ChurchTaxCalculator calc = new ChurchTaxCalculator();

    @Test
    void ninePercentRoundedDown() {
        assertThat(calc.churchTaxCents(65_016, FederalState.NW, true)).isEqualTo(5_851L);   // 5.851,44
        assertThat(calc.churchTaxCents(11, FederalState.HE, true)).isEqualTo(0L);           // 0,99
    }

    @Test
    void eightPercentInBavariaAndBadenWuerttemberg() {
        assertThat(calc.churchTaxCents(65_016, FederalState.BY, true)).isEqualTo(5_201L);   // 5.201,28
        assertThat(calc.churchTaxCents(65_016, FederalState.BW, true)).isEqualTo(5_201L);
        assertThat(calc.rate(FederalState.BY)).isEqualByComparingTo("8");
        assertThat(calc.rate(FederalState.SN)).isEqualByComparingTo("9");
    }

    @Test
    void zeroWithoutMembership() {
        assertThat(calc.churchTaxCents(65_016, FederalState.NW, false)).isEqualTo(0L);
    }
}
