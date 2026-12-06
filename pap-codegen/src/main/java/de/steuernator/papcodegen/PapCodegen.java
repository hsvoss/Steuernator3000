package de.steuernator.papcodegen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Kommandozeile: {@code PapCodegen <inputDir> <outputDir> <package>}.
 *
 * <p>Übersetzt jede Datei {@code *.xml} aus {@code inputDir} in eine Java-Klasse (Klassenname aus dem
 * Dateinamen) und erzeugt zusätzlich die Fabrik {@code GeneratedPaps}. {@code outputDir} ist das
 * Quellwurzelverzeichnis; die Paketordner werden darunter angelegt.
 */
public final class PapCodegen {

    private final PapParser parser = new PapParser();
    private final JavaEmitter emitter = new JavaEmitter();

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            System.err.println("Aufruf: PapCodegen <inputDir> <outputDir> <package>");
            System.exit(2);
            return;
        }
        List<Path> written = new PapCodegen().generate(Paths.get(args[0]), Paths.get(args[1]), args[2]);
        System.out.println("pap-codegen: " + written.size() + " Datei(en) nach " + args[1] + " geschrieben");
    }

    /**
     * Generiert alle Klassen.
     *
     * @return geschriebene Dateien (PAP-Klassen in Dateinamen-Reihenfolge, zuletzt die Fabrik)
     */
    public List<Path> generate(Path inputDir, Path outputDir, String targetPackage) throws IOException {
        if (!Files.isDirectory(inputDir)) {
            throw new IOException("Eingabeverzeichnis existiert nicht: " + inputDir);
        }
        validatePackage(targetPackage);
        List<Path> xmlFiles = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(inputDir)) {
            for (Path p : ds) {
                if (Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".xml")) {
                    xmlFiles.add(p);
                }
            }
        }
        Collections.sort(xmlFiles);
        if (xmlFiles.isEmpty()) {
            throw new IOException("Keine *.xml in " + inputDir);
        }

        Path pkgDir = outputDir;
        for (String part : targetPackage.split("\\.")) {
            pkgDir = pkgDir.resolve(part);
        }
        Files.createDirectories(pkgDir);

        List<PapModel> models = new ArrayList<>();
        Set<String> classNames = new HashSet<>();
        List<Path> written = new ArrayList<>();
        for (Path xml : xmlFiles) {
            PapModel model = parser.parse(xml);
            if (JavaEmitter.FACTORY_CLASS.equals(model.className()) || !classNames.add(model.className())) {
                throw new PapParseException(xml + ": Klassenname kollidiert: " + model.className());
            }
            models.add(model);
            Path target = pkgDir.resolve(model.className() + ".java");
            Files.write(target, emitter.emitPap(model, targetPackage).getBytes(StandardCharsets.UTF_8));
            written.add(target);
        }
        Path factory = pkgDir.resolve(JavaEmitter.FACTORY_CLASS + ".java");
        Files.write(factory, emitter.emitFactory(models, targetPackage).getBytes(StandardCharsets.UTF_8));
        written.add(factory);
        return written;
    }

    private static void validatePackage(String pkg) {
        if (pkg.isEmpty()) {
            throw new IllegalArgumentException("Paketname darf nicht leer sein");
        }
        for (String part : pkg.split("\\.", -1)) {
            boolean ok = !part.isEmpty() && Character.isJavaIdentifierStart(part.charAt(0));
            for (int i = 1; ok && i < part.length(); i++) {
                ok = Character.isJavaIdentifierPart(part.charAt(i));
            }
            if (!ok) {
                throw new IllegalArgumentException("Ungültiger Paketname: " + pkg);
            }
        }
    }
}
