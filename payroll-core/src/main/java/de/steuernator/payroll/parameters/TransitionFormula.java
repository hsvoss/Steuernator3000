package de.steuernator.payroll.parameters;

/**
 * Fassung der Formeln für den Übergangsbereich (§ 20 Abs. 2a SGB IV, § 2 Abs. 2 BVV).
 */
public enum TransitionFormula {

    /**
     * Fassung bis 09/2022: eine beitragspflichtige Einnahme für den Gesamtbeitrag; der Arbeitgeber trägt
     * den halben Beitrag auf das tatsächliche Arbeitsentgelt, der Arbeitnehmer den Rest.
     */
    A,

    /**
     * Fassung ab 10/2022: getrennte beitragspflichtige Einnahmen für den Gesamtbeitrag und den
     * Arbeitnehmeranteil; der Arbeitgeber trägt den Rest.
     */
    B
}
