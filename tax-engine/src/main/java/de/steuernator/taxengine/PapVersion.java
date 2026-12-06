package de.steuernator.taxengine;

import java.time.YearMonth;
import java.util.Objects;

/**
 * Eine PAP-Version mit ihrem Gültigkeitszeitraum (Lohnzahlungszeiträume, beide Grenzen inklusive).
 *
 * <p>{@code available=false} kennzeichnet bekannte Zeiträume, für die kein XML-Pseudocode vorliegt
 * (z. B. Lohnsteuer2024); {@code sourceFile} ist dann {@code null}.
 */
public final class PapVersion {

    private final String name;
    private final YearMonth validFrom;
    private final YearMonth validTo;
    private final boolean available;
    private final String sourceFile;

    public PapVersion(String name, YearMonth validFrom, YearMonth validTo, boolean available, String sourceFile) {
        this.name = Objects.requireNonNull(name, "name");
        this.validFrom = Objects.requireNonNull(validFrom, "validFrom");
        this.validTo = Objects.requireNonNull(validTo, "validTo");
        if (validTo.isBefore(validFrom)) {
            throw new IllegalArgumentException(name + ": validTo vor validFrom");
        }
        if (available && sourceFile == null) {
            throw new IllegalArgumentException(name + ": verfügbare Version braucht sourceFile");
        }
        this.available = available;
        this.sourceFile = sourceFile;
    }

    /** Name der Version = Name der generierten Klasse (z. B. {@code Lohnsteuer2022AbJuni}). */
    public String name() { return name; }
    public YearMonth validFrom() { return validFrom; }
    public YearMonth validTo() { return validTo; }
    public boolean available() { return available; }
    /** XML-Datei unter {@code tax-engine/src/main/pap}, {@code null} wenn nicht verfügbar. */
    public String sourceFile() { return sourceFile; }

    public boolean covers(YearMonth period) {
        return !period.isBefore(validFrom) && !period.isAfter(validTo);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PapVersion)) {
            return false;
        }
        PapVersion that = (PapVersion) o;
        return available == that.available && name.equals(that.name) && validFrom.equals(that.validFrom)
                && validTo.equals(that.validTo) && Objects.equals(sourceFile, that.sourceFile);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, validFrom, validTo, available, sourceFile);
    }

    @Override
    public String toString() {
        return "PapVersion[" + name + ", " + validFrom + ".." + validTo + (available ? "" : ", nicht verfügbar") + "]";
    }
}
