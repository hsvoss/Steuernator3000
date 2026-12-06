package de.steuernator.payroll;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Kurve über Jahresbruttogehälter; je Punkt ein Monatsergebnis (LZZ = Monat). */
public final class NetSalaryCurve {

    private final String papVersion;
    private final List<Point> points;

    public NetSalaryCurve(String papVersion, List<Point> points) {
        this.papVersion = Objects.requireNonNull(papVersion, "papVersion");
        this.points = Collections.unmodifiableList(new ArrayList<>(points));
    }

    public String papVersion() { return papVersion; }
    public List<Point> points() { return points; }

    /** Ein Kurvenpunkt: Jahresbrutto und das Monatsergebnis für Jahresbrutto / 12. */
    public static final class Point {
        private final long yearlyGrossCents;
        private final NetSalaryOutput monthly;

        public Point(long yearlyGrossCents, NetSalaryOutput monthly) {
            this.yearlyGrossCents = yearlyGrossCents;
            this.monthly = Objects.requireNonNull(monthly, "monthly");
        }

        public long yearlyGrossCents() { return yearlyGrossCents; }
        public NetSalaryOutput monthly() { return monthly; }
    }
}
