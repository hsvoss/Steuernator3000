package de.steuernator.papcodegen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-Memory-Modell eines BMF-Programmablaufplans (PAP), wie er im XML-Pseudocode beschrieben ist.
 *
 * <p>Das Modell ist bewusst dumm: Ausdrücke ({@code EVAL exec}, {@code IF expr}, Konstanten- und
 * Default-Werte) sind Java-Quelltext und werden unverändert übernommen.
 */
public final class PapModel {

    /** Herkunft einer Variablen im XML. */
    public enum VariableKind { INPUT, OUTPUT, INTERNAL }

    private final String papName;
    private final String version;
    private final String versionNummer;
    private final String className;
    private final String sourceFile;
    private final List<Variable> variables;
    private final List<Constant> constants;
    private final List<Method> methods;
    private final List<Statement> main;

    public PapModel(String papName, String version, String versionNummer, String className, String sourceFile,
                    List<Variable> variables, List<Constant> constants, List<Method> methods,
                    List<Statement> main) {
        this.papName = papName;
        this.version = version;
        this.versionNummer = versionNummer;
        this.className = className;
        this.sourceFile = sourceFile;
        this.variables = Collections.unmodifiableList(new ArrayList<>(variables));
        this.constants = Collections.unmodifiableList(new ArrayList<>(constants));
        this.methods = Collections.unmodifiableList(new ArrayList<>(methods));
        this.main = Collections.unmodifiableList(new ArrayList<>(main));
    }

    /** Wert des Attributs {@code PAP/@name}, z. B. {@code Lohnsteuer2022MaiBig}. */
    public String papName() { return papName; }
    public String version() { return version; }
    public String versionNummer() { return versionNummer; }
    /** Java-Klassenname (aus dem Dateinamen abgeleitet). */
    public String className() { return className; }
    public String sourceFile() { return sourceFile; }
    public List<Variable> variables() { return variables; }
    public List<Constant> constants() { return constants; }
    public List<Method> methods() { return methods; }
    public List<Statement> main() { return main; }

    public List<Variable> variablesOfKind(VariableKind kind) {
        List<Variable> result = new ArrayList<>();
        for (Variable v : variables) {
            if (v.kind() == kind) {
                result.add(v);
            }
        }
        return result;
    }

    /** INPUT, OUTPUT oder INTERNAL. */
    public static final class Variable {
        private final VariableKind kind;
        private final String name;
        private final String type;
        private final String defaultValue;
        private final String regexTest;
        private final String regexTransform;
        private final String outputGroup;
        private final String comment;

        public Variable(VariableKind kind, String name, String type, String defaultValue,
                        String regexTest, String regexTransform, String outputGroup, String comment) {
            this.kind = kind;
            this.name = name;
            this.type = type;
            this.defaultValue = defaultValue;
            this.regexTest = regexTest;
            this.regexTransform = regexTransform;
            this.outputGroup = outputGroup;
            this.comment = comment;
        }

        public VariableKind kind() { return kind; }
        public String name() { return name; }
        /** Java-Typ wie im XML ({@code int}, {@code double}, {@code BigDecimal}, ...). */
        public String type() { return type; }
        /** Default-Ausdruck aus dem XML oder {@code null}, wenn keiner angegeben ist. */
        public String defaultValue() { return defaultValue; }
        public String regexTest() { return regexTest; }
        public String regexTransform() { return regexTransform; }
        /** {@code OUTPUTS/@type} (z. B. STANDARD, DBA) für Ausgaben, sonst {@code null}. */
        public String outputGroup() { return outputGroup; }
        /** Unmittelbar vorangehender XML-Kommentar (fachliche Beschreibung) oder {@code null}. */
        public String comment() { return comment; }
    }

    /** CONSTANT. */
    public static final class Constant {
        private final String name;
        private final String type;
        private final String value;
        private final String comment;

        public Constant(String name, String type, String value, String comment) {
            this.name = name;
            this.type = type;
            this.value = value;
            this.comment = comment;
        }

        public String name() { return name; }
        public String type() { return type; }
        public String value() { return value; }
        public String comment() { return comment; }
    }

    /** METHOD. */
    public static final class Method {
        private final String name;
        private final List<Statement> body;
        private final String comment;

        public Method(String name, List<Statement> body, String comment) {
            this.name = name;
            this.body = Collections.unmodifiableList(new ArrayList<>(body));
            this.comment = comment;
        }

        public String name() { return name; }
        public List<Statement> body() { return body; }
        public String comment() { return comment; }
    }

    /** Anweisung innerhalb von MAIN, METHOD, THEN oder ELSE. */
    public abstract static class Statement {
        Statement() {
        }
    }

    /** {@code <EVAL exec="..."/>}: Java-Anweisung. */
    public static final class Eval extends Statement {
        private final String exec;

        public Eval(String exec) {
            this.exec = exec;
        }

        public String exec() { return exec; }
    }

    /** {@code <EXECUTE method="..."/>}: Aufruf einer PAP-Methode. */
    public static final class Execute extends Statement {
        private final String method;

        public Execute(String method) {
            this.method = method;
        }

        public String method() { return method; }
    }

    /** {@code <IF expr="..."><THEN>..</THEN><ELSE>..</ELSE></IF>}. */
    public static final class If extends Statement {
        private final String expr;
        private final List<Statement> thenBranch;
        private final List<Statement> elseBranch;

        public If(String expr, List<Statement> thenBranch, List<Statement> elseBranch) {
            this.expr = expr;
            this.thenBranch = Collections.unmodifiableList(new ArrayList<>(thenBranch));
            this.elseBranch = elseBranch == null ? null : Collections.unmodifiableList(new ArrayList<>(elseBranch));
        }

        public String expr() { return expr; }
        public List<Statement> thenBranch() { return thenBranch; }
        /** {@code null}, wenn kein ELSE-Zweig existiert. */
        public List<Statement> elseBranch() { return elseBranch; }
    }

    /** XML-Kommentar innerhalb eines Anweisungsblocks; wird als Java-Kommentar übernommen. */
    public static final class Comment extends Statement {
        private final String text;

        public Comment(String text) {
            this.text = text;
        }

        public String text() { return text; }
    }
}
