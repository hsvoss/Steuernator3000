package de.steuernator.payroll;

/** Art der Krankenversicherung. */
public enum HealthInsuranceType {
    /** Gesetzlich pflichtversichert. */
    STATUTORY,
    /** Freiwillig gesetzlich versichert; Arbeitgeberzuschuss wie Arbeitgeberanteil (§ 257 Abs. 1 SGB V). */
    VOLUNTARY_STATUTORY,
    /** Privat versichert (PKV + private Pflegepflichtversicherung). */
    PRIVATE;

    /** {@code true} für gesetzlich (pflicht- oder freiwillig) Versicherte. */
    public boolean isStatutory() {
        return this != PRIVATE;
    }
}
