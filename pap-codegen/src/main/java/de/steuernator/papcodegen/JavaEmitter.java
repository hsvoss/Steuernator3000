package de.steuernator.papcodegen;

import java.util.List;
import java.util.Locale;

/**
 * Erzeugt aus einem {@link PapModel} Java-Quelltext (Sprachniveau Java 11).
 *
 * <p>Die generierte Klasse implementiert {@code de.steuernator.taxengine.pap.Pap} und nutzt
 * {@code de.steuernator.taxengine.pap.PapValues} für die Typkonvertierung in {@code setInput}. Beide
 * liegen im Modul {@code tax-engine} und werden nicht generiert.
 *
 * <p>Ausdrücke aus {@code EVAL}, {@code IF}, {@code CONSTANT} und {@code default} werden wörtlich
 * übernommen – der Generator interpretiert keine Steuerlogik.
 */
public final class JavaEmitter {

    /** Paket der handgeschriebenen Laufzeit-Typen ({@code Pap}, {@code PapValues}). */
    public static final String RUNTIME_PACKAGE = "de.steuernator.taxengine.pap";
    /** Name der mitgenerierten Fabrikklasse. */
    public static final String FACTORY_CLASS = "GeneratedPaps";

    private static final String INDENT = "    ";

    public String emitPap(PapModel model, String targetPackage) {
        StringBuilder sb = new StringBuilder(64 * 1024);
        String cls = model.className();
        header(sb, targetPackage, "Quelle: " + model.sourceFile());
        sb.append("import java.math.BigDecimal;\n");
        sb.append("import java.util.Arrays;\n");
        sb.append("import java.util.Collections;\n");
        sb.append("import java.util.LinkedHashSet;\n");
        sb.append("import java.util.Set;\n\n");
        sb.append("import ").append(RUNTIME_PACKAGE).append(".Pap;\n");
        sb.append("import ").append(RUNTIME_PACKAGE).append(".PapValues;\n\n");

        sb.append("/**\n");
        sb.append(" * Programmablaufplan <b>").append(javadoc(model.papName())).append("</b>")
                .append(" (version=").append(javadoc(model.version()))
                .append(", versionNummer=").append(javadoc(model.versionNummer())).append(").\n");
        sb.append(" *\n * <p>Automatisch generiert von pap-codegen aus {@code ").append(javadoc(model.sourceFile()))
                .append("}. Nicht von Hand ändern.\n");
        sb.append(" * Instanzen sind nicht threadsicher: pro Berechnung eine neue Instanz verwenden.\n */\n");
        sb.append("@SuppressWarnings(\"deprecation\")\n");
        sb.append("public final class ").append(cls).append(" implements Pap {\n\n");

        sb.append(INDENT).append("/** Wert von {@code PAP/@name} im XML. */\n");
        sb.append(INDENT).append("public static final String PAP_NAME = ").append(literal(model.papName())).append(";\n");
        sb.append(INDENT).append("/** Dateiname des XML-Pseudocodes. */\n");
        sb.append(INDENT).append("public static final String SOURCE_FILE = ").append(literal(model.sourceFile())).append(";\n\n");

        List<PapModel.Variable> inputs = model.variablesOfKind(PapModel.VariableKind.INPUT);
        List<PapModel.Variable> outputs = model.variablesOfKind(PapModel.VariableKind.OUTPUT);
        List<PapModel.Variable> internals = model.variablesOfKind(PapModel.VariableKind.INTERNAL);

        nameSet(sb, "INPUT_NAMES", inputs);
        nameSet(sb, "OUTPUT_NAMES", outputs);

        sb.append(INDENT).append("// ---------------------------------------------------------------- CONSTANTS\n\n");
        for (PapModel.Constant c : model.constants()) {
            fieldDoc(sb, c.comment(), null);
            sb.append(INDENT).append("private static final ").append(c.type()).append(' ').append(c.name())
                    .append(" = ").append(oneLine(c.value())).append(";\n\n");
        }

        sb.append(INDENT).append("// ---------------------------------------------------------------- INPUTS\n\n");
        for (PapModel.Variable v : inputs) {
            field(sb, v);
        }
        sb.append(INDENT).append("// ---------------------------------------------------------------- OUTPUTS\n\n");
        for (PapModel.Variable v : outputs) {
            field(sb, v);
        }
        sb.append(INDENT).append("// ---------------------------------------------------------------- INTERNALS\n\n");
        for (PapModel.Variable v : internals) {
            field(sb, v);
        }

        sb.append(INDENT).append("// ---------------------------------------------------------------- BMF-Stil Setter/Getter\n\n");
        for (PapModel.Variable v : inputs) {
            sb.append(INDENT).append("/** Eingabe {@code ").append(v.name()).append("}. */\n");
            sb.append(INDENT).append("public void set").append(accessorSuffix(v.name())).append('(')
                    .append(v.type()).append(" arg0) {\n");
            sb.append(INDENT).append(INDENT).append("this.").append(v.name()).append(" = arg0;\n");
            sb.append(INDENT).append("}\n\n");
        }
        for (PapModel.Variable v : outputs) {
            sb.append(INDENT).append("/** Ausgabe {@code ").append(v.name()).append("} (Gruppe ")
                    .append(javadoc(v.outputGroup())).append("). */\n");
            sb.append(INDENT).append("public ").append(v.type()).append(" get").append(accessorSuffix(v.name()))
                    .append("() {\n");
            sb.append(INDENT).append(INDENT).append("return this.").append(v.name()).append(";\n");
            sb.append(INDENT).append("}\n\n");
        }

        sb.append(INDENT).append("// ---------------------------------------------------------------- Pap\n\n");
        sb.append(INDENT).append("@Override\n");
        sb.append(INDENT).append("public String papName() {\n");
        sb.append(INDENT).append(INDENT).append("return PAP_NAME;\n");
        sb.append(INDENT).append("}\n\n");
        sb.append(INDENT).append("@Override\n");
        sb.append(INDENT).append("public Set<String> inputNames() {\n");
        sb.append(INDENT).append(INDENT).append("return INPUT_NAMES;\n");
        sb.append(INDENT).append("}\n\n");
        sb.append(INDENT).append("@Override\n");
        sb.append(INDENT).append("public Set<String> outputNames() {\n");
        sb.append(INDENT).append(INDENT).append("return OUTPUT_NAMES;\n");
        sb.append(INDENT).append("}\n\n");

        sb.append(INDENT).append("@Override\n");
        sb.append(INDENT).append("public void setInput(String name, Object value) {\n");
        sb.append(INDENT).append(INDENT).append("if (name == null) {\n");
        sb.append(INDENT).append(INDENT).append(INDENT)
                .append("throw new IllegalArgumentException(\"Eingabename darf nicht null sein\");\n");
        sb.append(INDENT).append(INDENT).append("}\n");
        sb.append(INDENT).append(INDENT).append("switch (name) {\n");
        for (PapModel.Variable v : inputs) {
            sb.append(INDENT).append(INDENT).append(INDENT).append("case ").append(literal(v.name())).append(":\n");
            sb.append(INDENT).append(INDENT).append(INDENT).append(INDENT).append("this.").append(v.name())
                    .append(" = ").append(converter(v.type())).append("(name, value);\n");
            sb.append(INDENT).append(INDENT).append(INDENT).append(INDENT).append("return;\n");
        }
        sb.append(INDENT).append(INDENT).append(INDENT).append("default:\n");
        sb.append(INDENT).append(INDENT).append(INDENT).append(INDENT)
                .append("throw new IllegalArgumentException(\"Unbekannte Eingabe '\" + name + \"' für \" + PAP_NAME);\n");
        sb.append(INDENT).append(INDENT).append("}\n");
        sb.append(INDENT).append("}\n\n");

        sb.append(INDENT).append("@Override\n");
        sb.append(INDENT).append("public BigDecimal getOutput(String name) {\n");
        sb.append(INDENT).append(INDENT).append("if (name == null) {\n");
        sb.append(INDENT).append(INDENT).append(INDENT)
                .append("throw new IllegalArgumentException(\"Ausgabename darf nicht null sein\");\n");
        sb.append(INDENT).append(INDENT).append("}\n");
        sb.append(INDENT).append(INDENT).append("switch (name) {\n");
        for (PapModel.Variable v : outputs) {
            sb.append(INDENT).append(INDENT).append(INDENT).append("case ").append(literal(v.name())).append(":\n");
            sb.append(INDENT).append(INDENT).append(INDENT).append(INDENT).append("return ")
                    .append(toBigDecimal(v)).append(";\n");
        }
        sb.append(INDENT).append(INDENT).append(INDENT).append("default:\n");
        sb.append(INDENT).append(INDENT).append(INDENT).append(INDENT)
                .append("throw new IllegalArgumentException(\"Unbekannte Ausgabe '\" + name + \"' für \" + PAP_NAME);\n");
        sb.append(INDENT).append(INDENT).append("}\n");
        sb.append(INDENT).append("}\n\n");

        sb.append(INDENT).append("/** Hauptprogramm (MAIN) des PAP. */\n");
        sb.append(INDENT).append("@Override\n");
        sb.append(INDENT).append("public void calculate() {\n");
        statements(sb, model.main(), 2);
        sb.append(INDENT).append("}\n");

        for (PapModel.Method m : model.methods()) {
            sb.append('\n');
            if (m.comment() != null && !m.comment().isEmpty()) {
                sb.append(INDENT).append("/**\n");
                for (String line : m.comment().split("\n")) {
                    sb.append(INDENT).append(" * ").append(javadoc(line)).append('\n');
                }
                sb.append(INDENT).append(" */\n");
            }
            sb.append(INDENT).append("private void ").append(m.name()).append("() {\n");
            statements(sb, m.body(), 2);
            sb.append(INDENT).append("}\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    /** Fabrik für alle generierten Klassen – erlaubt Instanziierung ohne Reflection. */
    public String emitFactory(List<PapModel> models, String targetPackage) {
        StringBuilder sb = new StringBuilder();
        header(sb, targetPackage, "Fabrik aller generierten PAP-Klassen");
        sb.append("import java.util.Collections;\n");
        sb.append("import java.util.LinkedHashMap;\n");
        sb.append("import java.util.Map;\n");
        sb.append("import java.util.function.Supplier;\n\n");
        sb.append("import ").append(RUNTIME_PACKAGE).append(".Pap;\n\n");
        sb.append("/**\n * Verzeichnis aller aus PAP-XML generierten Klassen (Schlüssel: Klassenname).\n");
        sb.append(" * Automatisch generiert von pap-codegen. Nicht von Hand ändern.\n */\n");
        sb.append("public final class ").append(FACTORY_CLASS).append(" {\n\n");
        sb.append(INDENT).append("private static final Map<String, Supplier<Pap>> FACTORIES;\n");
        sb.append(INDENT).append("private static final Map<String, String> SOURCE_FILES;\n\n");
        sb.append(INDENT).append("static {\n");
        sb.append(INDENT).append(INDENT).append("Map<String, Supplier<Pap>> f = new LinkedHashMap<>();\n");
        sb.append(INDENT).append(INDENT).append("Map<String, String> s = new LinkedHashMap<>();\n");
        for (PapModel m : models) {
            sb.append(INDENT).append(INDENT).append("f.put(").append(literal(m.className())).append(", ")
                    .append(m.className()).append("::new);\n");
            sb.append(INDENT).append(INDENT).append("s.put(").append(literal(m.className())).append(", ")
                    .append(m.className()).append(".SOURCE_FILE);\n");
        }
        sb.append(INDENT).append(INDENT).append("FACTORIES = Collections.unmodifiableMap(f);\n");
        sb.append(INDENT).append(INDENT).append("SOURCE_FILES = Collections.unmodifiableMap(s);\n");
        sb.append(INDENT).append("}\n\n");
        sb.append(INDENT).append("private ").append(FACTORY_CLASS).append("() {\n").append(INDENT).append("}\n\n");
        sb.append(INDENT).append("/** Klassenname → Konstruktor. */\n");
        sb.append(INDENT).append("public static Map<String, Supplier<Pap>> factories() {\n");
        sb.append(INDENT).append(INDENT).append("return FACTORIES;\n").append(INDENT).append("}\n\n");
        sb.append(INDENT).append("/** Klassenname → XML-Dateiname. */\n");
        sb.append(INDENT).append("public static Map<String, String> sourceFiles() {\n");
        sb.append(INDENT).append(INDENT).append("return SOURCE_FILES;\n").append(INDENT).append("}\n\n");
        sb.append(INDENT).append("/** Neue Instanz der generierten Klasse {@code className}. */\n");
        sb.append(INDENT).append("public static Pap create(String className) {\n");
        sb.append(INDENT).append(INDENT).append("Supplier<Pap> s = FACTORIES.get(className);\n");
        sb.append(INDENT).append(INDENT).append("if (s == null) {\n");
        sb.append(INDENT).append(INDENT).append(INDENT)
                .append("throw new IllegalArgumentException(\"Kein generierter PAP: \" + className);\n");
        sb.append(INDENT).append(INDENT).append("}\n");
        sb.append(INDENT).append(INDENT).append("return s.get();\n");
        sb.append(INDENT).append("}\n");
        sb.append("}\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------------------------------

    private void statements(StringBuilder sb, List<PapModel.Statement> stmts, int depth) {
        String ind = repeat(depth);
        for (PapModel.Statement s : stmts) {
            if (s instanceof PapModel.Eval) {
                String exec = oneLine(((PapModel.Eval) s).exec());
                while (exec.endsWith(";")) {
                    exec = exec.substring(0, exec.length() - 1).trim();
                }
                if (!exec.isEmpty()) {
                    sb.append(ind).append(exec).append(";\n");
                }
            } else if (s instanceof PapModel.Execute) {
                sb.append(ind).append(((PapModel.Execute) s).method()).append("();\n");
            } else if (s instanceof PapModel.If) {
                PapModel.If i = (PapModel.If) s;
                sb.append(ind).append("if (").append(oneLine(i.expr())).append(") {\n");
                statements(sb, i.thenBranch(), depth + 1);
                if (i.elseBranch() != null) {
                    sb.append(ind).append("} else {\n");
                    statements(sb, i.elseBranch(), depth + 1);
                }
                sb.append(ind).append("}\n");
            } else if (s instanceof PapModel.Comment) {
                for (String line : ((PapModel.Comment) s).text().split("\n")) {
                    sb.append(ind).append("// ").append(safeComment(line)).append('\n');
                }
            } else {
                throw new IllegalStateException("Unbekannte Anweisung " + s.getClass());
            }
        }
    }

    private void field(StringBuilder sb, PapModel.Variable v) {
        String extra = null;
        if (v.regexTest() != null && !v.regexTest().isEmpty()) {
            extra = "regex_test: " + v.regexTest();
        }
        if (v.regexTransform() != null && !v.regexTransform().isEmpty()) {
            extra = (extra == null ? "" : extra + "\n") + "regex_transform: " + v.regexTransform();
        }
        fieldDoc(sb, v.comment(), extra);
        sb.append(INDENT).append("private ").append(v.type()).append(' ').append(v.name()).append(" = ")
                .append(defaultExpression(v)).append(";\n\n");
    }

    private void fieldDoc(StringBuilder sb, String comment, String extra) {
        boolean hasComment = comment != null && !comment.isEmpty();
        if (!hasComment && extra == null) {
            return;
        }
        sb.append(INDENT).append("/**\n");
        if (hasComment) {
            for (String line : comment.split("\n")) {
                sb.append(INDENT).append(" * ").append(javadoc(line)).append('\n');
            }
        }
        if (extra != null) {
            for (String line : extra.split("\n")) {
                sb.append(INDENT).append(" * <p>").append(javadoc(line)).append('\n');
            }
        }
        sb.append(INDENT).append(" */\n");
    }

    static String defaultExpression(PapModel.Variable v) {
        if (v.defaultValue() != null) {
            return oneLine(v.defaultValue());
        }
        switch (v.type()) {
            case "int":
                return "0";
            case "long":
                return "0L";
            case "double":
                return "0.0";
            case "BigDecimal":
                return "BigDecimal.ZERO";
            default:
                return "null";
        }
    }

    private static String converter(String type) {
        switch (type) {
            case "int":
                return "PapValues.toInt";
            case "long":
                return "PapValues.toLong";
            case "double":
                return "PapValues.toDouble";
            case "BigDecimal":
                return "PapValues.toBigDecimal";
            default:
                throw new PapParseException("Typ " + type + " kann nicht als Eingabe gesetzt werden");
        }
    }

    private static String toBigDecimal(PapModel.Variable v) {
        switch (v.type()) {
            case "int":
            case "long":
                return "BigDecimal.valueOf(this." + v.name() + ")";
            case "double":
                return "BigDecimal.valueOf(this." + v.name() + ")";
            case "BigDecimal":
                return "this." + v.name();
            default:
                throw new PapParseException("Typ " + v.type() + " kann nicht als Ausgabe gelesen werden");
        }
    }

    /** BMF-Stil: {@code RE4 → Re4}, {@code LSTLZZ → Lstlzz}, {@code af → Af}. */
    static String accessorSuffix(String name) {
        return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    private static void header(StringBuilder sb, String pkg, String what) {
        sb.append("// GENERATED by pap-codegen (").append(safeComment(what)).append("). DO NOT EDIT.\n");
        if (pkg != null && !pkg.isEmpty()) {
            sb.append("package ").append(pkg).append(";\n\n");
        }
    }

    private void nameSet(StringBuilder sb, String constName, List<PapModel.Variable> vars) {
        sb.append(INDENT).append("private static final Set<String> ").append(constName)
                .append(" = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(");
        for (int i = 0; i < vars.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(literal(vars.get(i).name()));
        }
        sb.append(")));\n\n");
    }

    /**
     * Fasst Leerraum (Zeilenumbrüche, Tabs, mehrfache Leerzeichen – der XML-Parser normalisiert
     * Attributwerte bereits zu Leerzeichen) außerhalb von String-/Char-Literalen zu einem Leerzeichen
     * zusammen. Der Ausdruck selbst bleibt unverändert.
     */
    static String oneLine(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        char quote = 0;
        boolean pendingSpace = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                sb.append(c);
                if (c == '\\' && i + 1 < s.length()) {
                    sb.append(s.charAt(++i));
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (Character.isWhitespace(c)) {
                pendingSpace = sb.length() > 0;
                continue;
            }
            if (pendingSpace) {
                sb.append(' ');
                pendingSpace = false;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    static String literal(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c < 0x20 || c > 0x7e) {
                sb.append(String.format("\\u%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    /** Verhindert, dass Kommentartext den Java-Kommentar beendet oder Unicode-Escapes auslöst. */
    static String safeComment(String s) {
        return s.replace("\\u", "\\ u").replace("*/", "* /");
    }

    private static String javadoc(String s) {
        return safeComment(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("@", "&#64;");
    }

    private static String repeat(int depth) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            sb.append(INDENT);
        }
        return sb.toString();
    }
}
