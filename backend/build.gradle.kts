// Spring Boot REST-API. Server-Interfaces und Modelle werden beim Build aus api/openapi.yaml generiert
// (Contract First, ADR 0001) und nicht eingecheckt. Dieses Modul darf Java 21 nutzen.
plugins {
    java
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.openapi.generator)
}

val openApiSpec = "$rootDir/api/openapi.yaml"
val openApiOutputDir = layout.buildDirectory.dir("generated/openapi")

dependencies {
    implementation(project(":payroll-core"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation(libs.springdoc.webmvc.ui)

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly(libs.junit.platform.launcher)
}

openApiGenerate {
    generatorName.set("spring")
    inputSpec.set(openApiSpec)
    outputDir.set(openApiOutputDir.get().asFile.absolutePath)
    apiPackage.set("de.steuernator.api.generated.api")
    modelPackage.set("de.steuernator.api.generated.model")
    generateApiTests.set(false)
    generateModelTests.set(false)
    generateApiDocumentation.set(false)
    generateModelDocumentation.set(false)
    configOptions.set(
        mapOf(
            "interfaceOnly" to "true",
            "useSpringBoot3" to "true",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "openApiNullable" to "false",
            "useBeanValidation" to "true",
            "performBeanValidation" to "true",
            "documentationProvider" to "none",
            "dateLibrary" to "java8",
            // Enum-Konverter (Query-/Pfad-Parameter) im eigenen Paket statt org.openapitools.configuration
            "configPackage" to "de.steuernator.api.generated.configuration",
        ),
    )
}

sourceSets {
    main {
        java.srcDir(openApiOutputDir.map { it.dir("src/main/java") })
    }
}

tasks.named("compileJava") {
    dependsOn(tasks.named("openApiGenerate"))
}

// Statische Spec für Swagger UI ausliefern (/openapi.yaml) statt Code-Scan
tasks.named<ProcessResources>("processResources") {
    from(openApiSpec) {
        into("static")
    }
}

