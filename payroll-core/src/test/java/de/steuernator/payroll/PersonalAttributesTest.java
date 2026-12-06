package de.steuernator.payroll;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PersonalAttributesTest {

    private static NetSalaryInput.Builder base(int year, int month) {
        return NetSalaryInput.builder().year(year).month(month).grossCents(450_000).federalState(FederalState.NW)
                .healthInsurance(HealthInsuranceInput.statutory(null));
    }

    @Test
    void ageFallback22And23() {
        assertThat(PersonalAttributes.resolve(base(2026, 5).age(22).build()).childlessSurcharge()).isFalse();
        assertThat(PersonalAttributes.resolve(base(2026, 5).age(23).build()).childlessSurcharge()).isTrue();
        assertThat(PersonalAttributes.resolve(base(2026, 5).build()).childlessSurcharge()).isTrue(); // Standard 30
        assertThat(PersonalAttributes.resolve(base(2026, 5).build()).birthYear()).isEqualTo(1996);
    }

    @Test
    void birthYearIsMonthExactFromTheMonthAfterThe23rdBirthday() {
        // geboren 03/2003: 23. Geburtstag 03/2026 → Zuschlag ab 04/2026
        assertThat(PersonalAttributes.resolve(base(2026, 3).birthYear(2003).birthMonth(3).build()).childlessSurcharge())
                .isFalse();
        assertThat(PersonalAttributes.resolve(base(2026, 4).birthYear(2003).birthMonth(3).build()).childlessSurcharge())
                .isTrue();
        // Geburtsmonat fehlt → Januar
        assertThat(PersonalAttributes.resolve(base(2026, 1).birthYear(2003).build()).childlessSurcharge()).isFalse();
        assertThat(PersonalAttributes.resolve(base(2026, 2).birthYear(2003).build()).childlessSurcharge()).isTrue();
        // Geburtsjahr hat Vorrang vor dem Alter
        assertThat(PersonalAttributes.resolve(base(2026, 5).birthYear(2005).age(40).build()).childlessSurcharge())
                .isFalse();
    }

    @Test
    void bornBefore1940HasNoSurcharge() {
        assertThat(PersonalAttributes.resolve(base(2020, 5).birthYear(1939).build()).childlessSurcharge()).isFalse();
        assertThat(PersonalAttributes.resolve(base(2020, 5).birthYear(1940).build()).childlessSurcharge()).isTrue();
        assertThat(PersonalAttributes.resolve(base(2020, 5).age(81).build()).childlessSurcharge()).isFalse();
    }

    @Test
    void parentImpliedByChildrenOrChildAllowance() {
        PersonalAttributes p = PersonalAttributes.resolve(base(2026, 5).childrenUnder25(2).build());
        assertThat(p.parent()).isTrue();
        assertThat(p.parentImplied()).isTrue();
        assertThat(p.childlessSurcharge()).isFalse();
        PersonalAttributes z = PersonalAttributes.resolve(base(2026, 5).childAllowanceFactor(new BigDecimal("0.5")).build());
        assertThat(z.parentImplied()).isTrue();
        PersonalAttributes explicit = PersonalAttributes.resolve(base(2026, 5).parent(true).childrenUnder25(1).build());
        assertThat(explicit.parentImplied()).isFalse();
    }

    @Test
    void legalArea() {
        assertThat(PersonalAttributes.resolve(base(2024, 5).federalState(FederalState.SN).build()).eastLegalArea()).isTrue();
        assertThat(PersonalAttributes.resolve(base(2025, 5).federalState(FederalState.SN).build()).eastLegalArea()).isFalse();
        PersonalAttributes berlin = PersonalAttributes.resolve(base(2024, 5).federalState(FederalState.BE).build());
        assertThat(berlin.eastLegalArea()).isFalse();
        assertThat(berlin.legalAreaAssumed()).isTrue();
        PersonalAttributes berlinEast = PersonalAttributes.resolve(base(2024, 5).federalState(FederalState.BE)
                .pensionLegalArea(PensionLegalArea.EAST).build());
        assertThat(berlinEast.eastLegalArea()).isTrue();
        assertThat(berlinEast.legalAreaAssumed()).isFalse();
        assertThat(PersonalAttributes.resolve(base(2025, 5).federalState(FederalState.BE).build()).legalAreaAssumed())
                .isFalse();
    }

    @Test
    void reliefAmountForOldAge() {
        PersonalAttributes p = PersonalAttributes.resolve(base(2026, 5).birthYear(1961).build());
        assertThat(p.reliefAmountForOldAge(2026)).isTrue();
        assertThat(p.reliefAmountYear()).isEqualTo(2026);
        assertThat(PersonalAttributes.resolve(base(2026, 5).birthYear(1962).build()).reliefAmountForOldAge(2026)).isFalse();
    }
}
