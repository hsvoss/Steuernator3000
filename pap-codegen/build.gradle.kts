// Generator: BMF-PAP-XML -> Java-Quellcode. Nur JDK, keine Laufzeitabhängigkeiten.
// Quellcode muss mit Java 11 Sprachniveau kompilierbar bleiben (CLAUDE.md Regel 8).
plugins {
    application
}

application {
    mainClass.set("de.steuernator.papcodegen.PapCodegen")
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}
