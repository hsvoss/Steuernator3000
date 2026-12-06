rootProject.name = "steuernator3000"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

// Reine Java-Module (ohne Spring)
include("pap-codegen")    // Generator: BMF-PAP-XML -> Java-Quellcode
include("tax-engine")     // Lohnsteuer, Soli, KiSt-Bemessungsgrundlage (generiert aus PAP)
include("payroll-core")   // Sozialversicherung, Kirchensteuer, Brutto-Netto-Orchestrierung, Rechengrößen

// Anwendung
include("backend")        // Spring Boot, REST-API (Interfaces aus api/openapi.yaml generiert)
