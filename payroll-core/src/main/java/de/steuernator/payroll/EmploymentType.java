package de.steuernator.payroll;

/** Beschäftigungsart nach dem monatlichen Arbeitsentgelt (Rechengrößen-Dokument Abschnitt 5.2). */
public enum EmploymentType {
    /** Geringfügig entlohnte Beschäftigung, AE ≤ G (§ 8 Abs. 1 Nr. 1 SGB IV). */
    MINIJOB,
    /** Übergangsbereich, G < AE ≤ OG (§ 20 Abs. 2 SGB IV). */
    TRANSITION_ZONE,
    /** Reguläre Beschäftigung, AE > OG. */
    REGULAR
}
