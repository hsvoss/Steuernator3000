// Sozialversicherung, Kirchensteuer, Brutto-Netto-Orchestrierung, Rechengrößen je Gültigkeitszeitraum.
// Nur JDK + tax-engine. Quellcode muss mit Java 11 Sprachniveau kompilierbar bleiben (CLAUDE.md Regel 8).
plugins {
    `java-library`
}

dependencies {
    api(project(":tax-engine"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}
