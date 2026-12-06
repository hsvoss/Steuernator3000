package de.steuernator.taxengine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.YearMonth;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

import de.steuernator.taxengine.pap.generated.GeneratedPaps;

class PapRegistryTest {

    private final PapRegistry registry = PapRegistry.standard();

    private String versionAt(String period) {
        return registry.find(YearMonth.parse(period)).map(PapVersion::name).orElse(null);
    }

    @Test
    void mapsYearsToVersions() {
        assertThat(versionAt("2020-01")).isEqualTo("Lohnsteuer2020");
        assertThat(versionAt("2020-12")).isEqualTo("Lohnsteuer2020");
        assertThat(versionAt("2021-07")).isEqualTo("Lohnsteuer2021");
        assertThat(versionAt("2025-01")).isEqualTo("Lohnsteuer2025");
        assertThat(versionAt("2026-12")).isEqualTo("Lohnsteuer2026");
    }

    @Test
    void boundary2022MayJune() {
        assertThat(versionAt("2022-05")).isEqualTo("Lohnsteuer2022BisMai");
        assertThat(versionAt("2022-06")).isEqualTo("Lohnsteuer2022AbJuni");
        assertThat(registry.isAvailable(YearMonth.of(2022, 5))).isTrue();
        assertThat(registry.isAvailable(YearMonth.of(2022, 6))).isTrue();
    }

    @Test
    void boundary2023JuneJuly() {
        assertThat(versionAt("2023-06")).isEqualTo("Lohnsteuer2023BisJuni");
        assertThat(registry.isAvailable(YearMonth.of(2023, 6))).isTrue();
        assertThat(versionAt("2023-07")).isEqualTo("Lohnsteuer2023AbJuli");
        assertThat(registry.isAvailable(YearMonth.of(2023, 7))).isFalse();
    }

    @Test
    void boundary2024NovemberDecember() {
        assertThat(versionAt("2024-11")).isEqualTo("Lohnsteuer2024");
        assertThat(versionAt("2024-12")).isEqualTo("Lohnsteuer2024Dezember");
        assertThat(registry.isAvailable(YearMonth.of(2024, 11))).isFalse();
        assertThat(registry.isAvailable(YearMonth.of(2024, 12))).isFalse();
        assertThat(registry.isAvailable(YearMonth.of(2025, 1))).isTrue();
    }

    @Test
    void year2027IsKnownButNotAvailable() {
        assertThat(versionAt("2027-01")).isEqualTo("Lohnsteuer2027");
        assertThat(versionAt("2027-12")).isEqualTo("Lohnsteuer2027");
        assertThat(registry.isAvailable(YearMonth.of(2027, 1))).isFalse();
        assertThat(registry.find(YearMonth.of(2027, 1)).get().sourceFile()).isNull();
    }

    @Test
    void outsideCoveredRangeIsUnknown() {
        assertThat(registry.find(YearMonth.of(2019, 12))).isEmpty();
        assertThat(registry.find(YearMonth.of(2028, 1))).isEmpty();
        assertThat(registry.isAvailable(YearMonth.of(2019, 12))).isFalse();
    }

    @Test
    void coversEveryMonth2020To2027WithoutGaps() {
        for (YearMonth m = YearMonth.of(2020, 1); !m.isAfter(YearMonth.of(2027, 12)); m = m.plusMonths(1)) {
            assertThat(registry.find(m)).as(m.toString()).isPresent();
        }
        assertThat(registry.versions()).hasSize(11);
    }

    @Test
    void everyAvailableVersionHasGeneratedClassAndSourceFile() {
        for (PapVersion v : registry.versions()) {
            if (v.available()) {
                assertThat(GeneratedPaps.factories()).containsKey(v.name());
                assertThat(GeneratedPaps.sourceFiles().get(v.name())).isEqualTo(v.sourceFile());
            }
        }
        assertThat(GeneratedPaps.factories()).hasSize(7);
    }

    @Test
    void newInstanceThrowsForMissingPap() {
        assertThatThrownBy(() -> registry.newInstance(YearMonth.of(2024, 3)))
                .isInstanceOf(PapNotAvailableException.class)
                .hasMessageContaining("2024-03")
                .hasMessageContaining("Lohnsteuer2024");
    }

    @Test
    void rejectsOverlappingVersions() {
        PapVersion a = new PapVersion("A", YearMonth.of(2020, 1), YearMonth.of(2020, 6), false, null);
        PapVersion b = new PapVersion("B", YearMonth.of(2020, 6), YearMonth.of(2020, 12), false, null);
        assertThatThrownBy(() -> new PapRegistry(Arrays.asList(a, b), Collections.emptyMap()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAvailableVersionWithoutGeneratedClass() {
        PapVersion a = new PapVersion("Gibtsnicht", YearMonth.of(2020, 1), YearMonth.of(2020, 6), true, "x.xml");
        assertThatThrownBy(() -> new PapRegistry(Collections.singletonList(a), Collections.emptyMap()))
                .isInstanceOf(IllegalStateException.class);
    }
}
