package de.steuernator.payroll.tax;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import de.steuernator.payroll.FederalState;
import de.steuernator.payroll.HealthInsuranceInput;
import de.steuernator.payroll.NetSalaryCalculator;
import de.steuernator.payroll.NetSalaryInput;
import de.steuernator.payroll.NetSalaryOutput;
import de.steuernator.payroll.PayPeriod;
import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.taxengine.LohnsteuerEngine;

/**
 * Ende-zu-Ende-Abgleich fachliche Eingabe → {@link PapInputMapper} → PAP gegen die BMF-Schnittstelle.
 *
 * <p>Jeder Fall entspricht genau einem amtlichen Referenzfall aus
 * {@code tax-engine/src/test/resources/bmf-reference/<jahr>.csv} (Spalte {@code id} im Kommentar). Damit ist nicht
 * nur die PAP-Klasse, sondern auch die Belegung der PAP-Eingaben (KVZ, PVZ, PVS, PVA, ZKF, af/f, PKV, PKPV,
 * PKPVAGZ, LZZ) amtlich abgesichert. Die Kirchensteuer selbst ist keine BMF-Ausgabe; geprüft wird sie als
 * {@code floor(BK × Satz)}.
 */
@Tag("bmf-verified")
class BmfMappingReferenceTest {

    private final NetSalaryCalculator calculator =
            new NetSalaryCalculator(new LohnsteuerEngine(), new HardcodedParameterRepository());

    private static NetSalaryInput.Builder base(int year, int month, long grossCents, int taxClass) {
        return NetSalaryInput.builder().year(year).month(month).payPeriod(PayPeriod.MONTHLY).grossCents(grossCents)
                .taxClass(taxClass).federalState(FederalState.NW).age(30)
                .healthInsurance(HealthInsuranceInput.statutory(year == 2025 ? "2.5" : "2.9"));
    }

    private void assertTaxes(NetSalaryInput in, long lst, long soli, long bk) {
        NetSalaryOutput o = calculator.calculate(in);
        String label = in.yearMonth() + " StKl " + in.taxClass() + " " + in.grossCents();
        assertThat(o.taxes().incomeTaxCents()).as(label + " LSTLZZ").isEqualTo(lst);
        assertThat(o.taxes().solidaritySurchargeCents()).as(label + " SOLZLZZ").isEqualTo(soli);
        assertThat(o.taxes().churchTaxBaseCents()).as(label + " BK").isEqualTo(in.churchMember() ? bk : 0L);
        long expectedChurch = in.churchMember()
                ? BigDecimal.valueOf(bk).multiply(in.federalState().churchTaxRatePercent()).movePointLeft(2).longValue()
                : 0L;
        assertThat(o.taxes().churchTaxCents()).as(label + " KiSt").isEqualTo(expectedChurch);
    }

    /** 2026-I-M-4500-kinderlos: KVZ 2,90, PVZ 1. */
    @Test
    void y2026TaxClass1Childless() {
        assertTaxes(base(2026, 5, 450000, 1).build(), 65016, 0, 0);
    }

    /** 2026-I-M-4500-Sachsen: PVS 1, PVZ 1, R 1. */
    @Test
    void y2026Saxony() {
        assertTaxes(base(2026, 5, 450000, 1).federalState(FederalState.SN).churchMember(true).build(), 64291, 0, 64291);
    }

    /** 2026-I-M-4500-ZKF1 und 2026-III-M-4500-ZKF1: ein Kind, Elterneigenschaft → PVZ 0, PVA 0. */
    @Test
    void y2026OneChild() {
        assertTaxes(base(2026, 5, 450000, 1).childAllowanceFactor(BigDecimal.ONE).childrenUnder25(1).parent(true)
                .churchMember(true).build(), 65883, 0, 40908);
        assertTaxes(base(2026, 5, 450000, 3).childAllowanceFactor(BigDecimal.ONE).childrenUnder25(1).parent(true)
                .churchMember(true).build(), 30683, 0, 11283);
    }

    /** 2026-V-M-2000, 2026-VI-M-2000: ZKF wird bei V/VI nicht übergeben. */
    @Test
    void y2026TaxClasses5And6() {
        assertTaxes(base(2026, 5, 200000, 5).build(), 29800, 0, 0);
        assertTaxes(base(2026, 5, 200000, 6).build(), 34233, 0, 0);
    }

    /** 2026-I-J-54000: payPeriod YEARLY → LZZ 1. */
    @Test
    void y2026Yearly() {
        assertTaxes(base(2026, 5, 5_400_000, 1).payPeriod(PayPeriod.YEARLY).churchMember(true).build(),
                780200, 0, 780200);
    }

    /**
     * 2026-I-M-9000-PKV: PKV 1, PKPV 60000, PKPVAGZ 30000. Zuschuss aus payroll-core: KV min(500/2; 508,59) = 250 €,
     * PV min(100/2; 104,63) = 50 € → PKPVAGZ 300 €.
     */
    @Test
    void y2026PrivateInsuranceWithActualSubsidy() {
        NetSalaryInput in = base(2026, 5, 900000, 1).parent(true).churchMember(true)
                .healthInsurance(HealthInsuranceInput.privateInsurance(60000, 10000L, true)).build();
        assertTaxes(in, 235158, 7803, 235158);
    }

    /** 2026-IV-M-4500-Faktor: af 1, f 0,950, ZKF 2, 2 Kinder unter 25 → PVA 1, KVZ 3,10. */
    @Test
    void y2026FactorProcedureWithChildDiscount() {
        NetSalaryInput in = base(2026, 5, 450000, 4).factor(new BigDecimal("0.950"))
                .childAllowanceFactor(new BigDecimal("2")).childrenUnder25(2).parent(true).churchMember(true)
                .healthInsurance(HealthInsuranceInput.statutory("3.1")).build();
        assertTaxes(in, 62800, 0, 39050);
    }

    /** 2025-I-M-4500-kinderlos, 2025-III-M-4500-ZKF1, 2025-V-M-2000. */
    @Test
    void y2025Statutory() {
        assertTaxes(base(2025, 6, 450000, 1).churchMember(true).build(), 66275, 0, 66275);
        assertTaxes(base(2025, 6, 450000, 3).childAllowanceFactor(BigDecimal.ONE).childrenUnder25(1).parent(true)
                .churchMember(true).build(), 32083, 0, 12700);
        assertTaxes(base(2025, 6, 200000, 5).build(), 30633, 0, 0);
    }

    /** 2025-I-M-9000-PKV: bis 2025 PKV 2 (mit Zuschuss), der PAP rechnet den Zuschuss typisiert selbst. */
    @Test
    void y2025PrivateInsuranceWithSubsidy() {
        NetSalaryInput in = base(2025, 6, 900000, 1).parent(true).churchMember(true)
                .healthInsurance(HealthInsuranceInput.privateInsurance(60000, 10000L, true)).build();
        assertTaxes(in, 244541, 9316, 244541);
    }
}
