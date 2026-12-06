// Lohnsteuer, Solidaritätszuschlag, Kirchensteuer-Bemessungsgrundlage.
// Die PAP-Klassen werden beim Build von :pap-codegen aus src/main/pap/*.xml generiert.
// Handgeschriebener Quellcode muss mit Java 11 Sprachniveau kompilierbar bleiben (CLAUDE.md Regel 8).
plugins {
    `java-library`
}

val papCodegen: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
    description = "Klassenpfad des PAP-Generators"
}

dependencies {
    papCodegen(project(":pap-codegen"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val papSourceDir = layout.projectDirectory.dir("src/main/pap")
val papOutputDir = layout.buildDirectory.dir("generated/sources/pap/java/main")
val papPackage = "de.steuernator.taxengine.pap.generated"

val generatePap by tasks.registering(JavaExec::class) {
    group = "build"
    description = "Generiert Java-Klassen aus den BMF-PAP-XML-Dateien (src/main/pap)."

    classpath = papCodegen
    mainClass.set("de.steuernator.papcodegen.PapCodegen")

    inputs.files(fileTree(papSourceDir) { include("*.xml") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("papXml")
    inputs.property("papPackage", papPackage)
    outputs.dir(papOutputDir).withPropertyName("generatedSources")
    outputs.cacheIf { true }

    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            papSourceDir.asFile.absolutePath,
            papOutputDir.get().asFile.absolutePath,
            papPackage,
        )
    })

    // Verwaiste Klassen (z. B. nach Umbenennen eines XML) entfernen
    val outDir = papOutputDir
    doFirst {
        outDir.get().asFile.deleteRecursively()
    }
}

sourceSets {
    main {
        // Generiertes Verzeichnis als Quellverzeichnis; builtBy verknüpft es mit dem Task
        // (wichtig auch für IDE-Import und sourcesJar)
        java.srcDir(files(papOutputDir).builtBy(generatePap))
    }
}

tasks.named("compileJava") {
    dependsOn(generatePap)
}
