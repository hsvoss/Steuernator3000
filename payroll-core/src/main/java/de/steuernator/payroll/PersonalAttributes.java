package de.steuernator.payroll;

import java.time.YearMonth;
import java.util.Objects;

/**
 * Aus der Eingabe aufgelöste persönliche Merkmale (ADR 0005 Nr. 6, 9, 10).
 *
 * <ul>
 *   <li>Geburtsjahr: {@code birthYear} vorrangig, sonst {@code year − age}, sonst {@code year − 30}.</li>
 *   <li>Elterneigenschaft: {@code parent} oder implizit bei {@code childrenUnder25 > 0} bzw. {@code ZKF > 0}.</li>
 *   <li>Kinderlosenzuschlag (§ 55 Abs. 3 SGB XI): keine Elterneigenschaft, Geburt nach dem 31.12.1939 und
 *       23. Lebensjahr vollendet – mit Geburtsjahr monatsgenau ab dem Monat nach dem Geburtsmonat des
 *       23. Geburtstags (Geburtsmonat Standard 1), mit {@code age} allein vereinfacht {@code age ≥ 23}.</li>
 *   <li>Rechtskreis Ost: {@code pensionLegalArea} oder Standard aus dem Bundesland (Berlin → West).</li>
 * </ul>
 */
public final class PersonalAttributes {

    /** Standardalter, wenn weder Geburtsjahr noch Alter angegeben sind. */
    public static final int DEFAULT_AGE = 30;
    static final int CHILDLESS_SURCHARGE_AGE = 23;
    static final int FIRST_BIRTH_YEAR_WITH_SURCHARGE = 1940;
    /** Altersentlastungsbetrag: 64. Lebensjahr vor Beginn des Kalenderjahres vollendet (§ 24a EStG). */
    static final int RELIEF_AGE_OFFSET = 65;

    private final int birthYear;
    private final boolean parent;
    private final boolean parentImplied;
    private final boolean childlessSurcharge;
    private final boolean eastLegalArea;
    private final boolean legalAreaAssumed;

    private PersonalAttributes(int birthYear, boolean parent, boolean parentImplied, boolean childlessSurcharge,
                               boolean eastLegalArea, boolean legalAreaAssumed) {
        this.birthYear = birthYear;
        this.parent = parent;
        this.parentImplied = parentImplied;
        this.childlessSurcharge = childlessSurcharge;
        this.eastLegalArea = eastLegalArea;
        this.legalAreaAssumed = legalAreaAssumed;
    }

    public static PersonalAttributes resolve(NetSalaryInput in) {
        Objects.requireNonNull(in, "in");
        YearMonth period = in.yearMonth();
        boolean hasChildren = in.childrenUnder25() > 0 || in.childAllowanceFactor().signum() > 0;
        boolean parent = in.parent() || hasChildren;
        boolean parentImplied = !in.parent() && hasChildren;

        int birthYear;
        boolean surcharge;
        if (in.birthYear() != null) {
            birthYear = in.birthYear();
            int birthMonth = in.birthMonth() == null ? 1 : in.birthMonth();
            YearMonth surchargeFrom = YearMonth.of(birthYear + CHILDLESS_SURCHARGE_AGE, birthMonth).plusMonths(1);
            surcharge = !parent && birthYear >= FIRST_BIRTH_YEAR_WITH_SURCHARGE && !period.isBefore(surchargeFrom);
        } else {
            int age = in.age() == null ? DEFAULT_AGE : in.age();
            birthYear = in.year() - age;
            surcharge = !parent && age >= CHILDLESS_SURCHARGE_AGE && birthYear >= FIRST_BIRTH_YEAR_WITH_SURCHARGE;
        }

        boolean separateLegalAreas = in.year() < 2025;
        PensionLegalArea area = in.pensionLegalArea() != null ? in.pensionLegalArea()
                : in.federalState().defaultLegalArea();
        boolean assumed = separateLegalAreas && in.pensionLegalArea() == null && in.federalState().legalAreaAmbiguous();
        return new PersonalAttributes(birthYear, parent, parentImplied, surcharge,
                separateLegalAreas && area == PensionLegalArea.EAST, assumed);
    }

    /** Geburtsjahr (angegeben oder abgeleitet). */
    public int birthYear() { return birthYear; }
    /** Elterneigenschaft inkl. impliziter Ableitung. */
    public boolean parent() { return parent; }
    /** {@code true}, wenn die Elterneigenschaft nur abgeleitet wurde (Hinweis {@code PARENT_IMPLIED}). */
    public boolean parentImplied() { return parentImplied; }
    /** Kinderlosenzuschlag PV fällig (PAP {@code PVZ}). */
    public boolean childlessSurcharge() { return childlessSurcharge; }
    /** Rechtskreis Ost mit eigener BBG (nur bis 12/2024 {@code true} möglich). */
    public boolean eastLegalArea() { return eastLegalArea; }
    /** Rechtskreis wurde für Berlin angenommen (Hinweis {@code LEGAL_AREA_ASSUMED}). */
    public boolean legalAreaAssumed() { return legalAreaAssumed; }

    /** PAP {@code ALTER1}: 64. Lebensjahr vor Beginn des Kalenderjahres {@code year} vollendet. */
    public boolean reliefAmountForOldAge(int year) {
        return birthYear <= year - RELIEF_AGE_OFFSET;
    }

    /** PAP {@code AJAHR}: auf die Vollendung des 64. Lebensjahres folgendes Kalenderjahr. */
    public int reliefAmountYear() {
        return birthYear + RELIEF_AGE_OFFSET;
    }
}
