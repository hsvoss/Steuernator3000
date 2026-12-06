package de.steuernator.payroll.tax;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import de.steuernator.payroll.FederalState;

/**
 * Kirchensteuer = Bemessungsgrundlage (PAP {@code BK}) × Satz des Bundeslandes (8 % BY/BW, sonst 9 %),
 * auf volle Cent <b>abgerundet</b> ({@code docs/architecture/overview.md} Schritt 5). Kappung und
 * Mindestkirchensteuer sind nicht Teil von v1.
 */
public final class ChurchTaxCalculator {

    /** Kirchensteuer in Cent; 0 ohne Kirchenmitgliedschaft. */
    public long churchTaxCents(long churchTaxBaseCents, FederalState state, boolean churchMember) {
        Objects.requireNonNull(state, "state");
        if (!churchMember || churchTaxBaseCents <= 0) {
            return 0L;
        }
        return BigDecimal.valueOf(churchTaxBaseCents).multiply(state.churchTaxRatePercent()).movePointLeft(2)
                .setScale(0, RoundingMode.DOWN).longValueExact();
    }

    public BigDecimal rate(FederalState state) {
        return state.churchTaxRatePercent();
    }
}
