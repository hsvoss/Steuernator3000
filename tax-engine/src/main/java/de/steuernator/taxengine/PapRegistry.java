package de.steuernator.taxengine;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import de.steuernator.taxengine.pap.Pap;
import de.steuernator.taxengine.pap.generated.GeneratedPaps;

/**
 * Ordnet Lohnzahlungszeiträume ({@link YearMonth}) den PAP-Versionen zu.
 *
 * <p>Gültigkeiten laut {@code tax-engine/src/main/pap/README.md}. Zeiträume ohne verfügbaren
 * XML-Pseudocode sind als {@code available=false} eingetragen; Zeiträume außerhalb aller Einträge
 * (vor 2020, nach 2027) sind ebenfalls nicht verfügbar.
 */
public final class PapRegistry {

    private final List<PapVersion> versions;
    private final Map<String, Supplier<Pap>> factories;

    /**
     * @param versions  Versionen; dürfen sich nicht überschneiden
     * @param factories Klassenname → Konstruktor; jede verfügbare Version braucht einen Eintrag
     */
    public PapRegistry(List<PapVersion> versions, Map<String, Supplier<Pap>> factories) {
        List<PapVersion> sorted = new ArrayList<>(versions);
        sorted.sort(Comparator.comparing(PapVersion::validFrom));
        for (int i = 1; i < sorted.size(); i++) {
            PapVersion prev = sorted.get(i - 1);
            PapVersion cur = sorted.get(i);
            if (!cur.validFrom().isAfter(prev.validTo())) {
                throw new IllegalArgumentException("Überschneidung: " + prev + " und " + cur);
            }
        }
        for (PapVersion v : sorted) {
            if (v.available() && !factories.containsKey(v.name())) {
                throw new IllegalStateException("Keine generierte Klasse für " + v + " – fehlt "
                        + v.sourceFile() + " in src/main/pap?");
            }
        }
        this.versions = Collections.unmodifiableList(sorted);
        this.factories = Collections.unmodifiableMap(new LinkedHashMap<>(factories));
    }

    /** Standard-Registry mit allen bekannten Versionen 2020–2027 und den generierten Klassen. */
    public static PapRegistry standard() {
        List<PapVersion> v = new ArrayList<>();
        v.add(available("Lohnsteuer2020", "2020-01", "2020-12"));
        v.add(available("Lohnsteuer2021", "2021-01", "2021-12"));
        v.add(available("Lohnsteuer2022BisMai", "2022-01", "2022-05"));
        // Steuerentlastungsgesetz 2022: geänderter PAP ab Juni 2022
        v.add(available("Lohnsteuer2022AbJuni", "2022-06", "2022-12"));
        v.add(available("Lohnsteuer2023BisJuni", "2023-01", "2023-06"));
        v.add(missing("Lohnsteuer2023AbJuli", "2023-07", "2023-12"));
        v.add(missing("Lohnsteuer2024", "2024-01", "2024-11"));
        v.add(missing("Lohnsteuer2024Dezember", "2024-12", "2024-12"));
        v.add(available("Lohnsteuer2025", "2025-01", "2025-12"));
        v.add(available("Lohnsteuer2026", "2026-01", "2026-12"));
        v.add(missing("Lohnsteuer2027", "2027-01", "2027-12"));
        return new PapRegistry(v, GeneratedPaps.factories());
    }

    /** Alle Versionen, chronologisch. */
    public List<PapVersion> versions() {
        return versions;
    }

    /** Version, deren Zeitraum {@code period} enthält (auch nicht verfügbare). */
    public Optional<PapVersion> find(YearMonth period) {
        Objects.requireNonNull(period, "period");
        for (PapVersion v : versions) {
            if (v.covers(period)) {
                return Optional.of(v);
            }
        }
        return Optional.empty();
    }

    public boolean isAvailable(YearMonth period) {
        return find(period).map(PapVersion::available).orElse(false);
    }

    /**
     * Neue PAP-Instanz für {@code period}.
     *
     * @throws PapNotAvailableException wenn für den Zeitraum kein PAP vorliegt
     */
    public Pap newInstance(YearMonth period) {
        Optional<PapVersion> v = find(period);
        if (!v.isPresent()) {
            throw new PapNotAvailableException(period);
        }
        if (!v.get().available()) {
            throw new PapNotAvailableException(period, v.get().name());
        }
        return factories.get(v.get().name()).get();
    }

    private static PapVersion available(String name, String from, String to) {
        return new PapVersion(name, YearMonth.parse(from), YearMonth.parse(to), true, name + ".xml");
    }

    private static PapVersion missing(String name, String from, String to) {
        return new PapVersion(name, YearMonth.parse(from), YearMonth.parse(to), false, null);
    }
}
