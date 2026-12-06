package de.steuernator.payroll.parameters;

import java.time.YearMonth;
import java.util.List;

/**
 * Quelle der Rechengrößen der Sozialversicherung (ADR 0003). Die Fachlogik kennt nur dieses Interface;
 * erste Implementierung ist {@link HardcodedParameterRepository}, später folgt eine Supabase-Implementierung
 * (siehe {@code docs/architecture/supabase-migration.md}).
 *
 * <p>Vertrag: Für jeden Monat 01/2020–12/2027 liefert {@link #forMonth(YearMonth)} genau einen Parametersatz;
 * die Gültigkeitszeiträume aus {@link #all()} überschneiden sich nicht und sind lückenlos.
 */
public interface ParameterRepository {

    /**
     * Parametersatz, der im Abrechnungsmonat gilt.
     *
     * @throws ParametersNotFoundException wenn für den Monat keine Rechengrößen hinterlegt sind
     */
    SocialInsuranceParameters forMonth(YearMonth month);

    /** Alle Parametersätze, chronologisch nach {@code validFrom}. */
    List<SocialInsuranceParameters> all();
}
