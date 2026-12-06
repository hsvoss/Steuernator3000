package de.steuernator.papcodegen;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Comment;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Liest einen BMF-PAP-XML-Pseudocode (DOM, nur JDK) in ein {@link PapModel}.
 *
 * <p>Unterstützte Struktur (aus allen PAP-Dateien 2020–2026 ermittelt):
 * <pre>
 * PAP(name, version, versionNummer)
 *   VARIABLES
 *     INPUTS  / INPUT(name, type, default?, regex_test?, regex_transform?)
 *     OUTPUTS(type) / OUTPUT(name, type, default?)       (mehrfach, z. B. STANDARD und DBA)
 *     INTERNALS / INTERNAL(name, type, default?)
 *   CONSTANTS / CONSTANT(name, type, value)
 *   METHODS
 *     MAIN    / Anweisungen
 *     METHOD(name) / Anweisungen
 * Anweisungen: EVAL(exec) | EXECUTE(method) | IF(expr) / THEN / ELSE
 * </pre>
 *
 * <p>Eigenheiten der Originaldateien, die bewusst toleriert werden:
 * <ul>
 *   <li>UTF-8-BOM am Dateianfang,</li>
 *   <li>leeres {@code <script/>}-Element (Editor-Rest in Lohnsteuer2022BisMai.xml) – wird ignoriert,
 *       ein {@code script} mit Inhalt führt dagegen zu einem Fehler,</li>
 *   <li>Tippfehler {@code defaul="0"} statt {@code default} (Lohnsteuer2026.xml, VJAHR),</li>
 *   <li>Variablen ohne {@code default}: es gilt der Java-Nullwert des Typs ({@code 0}, {@code 0.0}),
 *       für {@code BigDecimal} abweichend von Java {@code BigDecimal.ZERO} statt {@code null}.</li>
 * </ul>
 * Alle anderen unbekannten Elemente oder Attribute führen zu einer {@link PapParseException}, damit
 * neue PAP-Konstrukte nicht stillschweigend verloren gehen.
 */
public final class PapParser {

    private static final Set<String> VARIABLE_ATTRIBUTES =
            new HashSet<>(Arrays.asList("name", "type", "default", "defaul", "regex_test", "regex_transform"));
    private static final Set<String> SUPPORTED_TYPES =
            new HashSet<>(Arrays.asList("int", "long", "double", "BigDecimal", "BigDecimal[]"));

    /** Parst die Datei; der Klassenname wird aus dem Dateinamen abgeleitet. */
    public PapModel parse(Path xmlFile) throws IOException {
        byte[] bytes = Files.readAllBytes(xmlFile);
        String fileName = xmlFile.getFileName().toString();
        return parse(bytes, fileName, classNameFromFileName(fileName));
    }

    public PapModel parse(byte[] xml, String sourceFile, String className) {
        Document doc = readDocument(stripBom(xml), sourceFile);
        Element root = doc.getDocumentElement();
        if (!"PAP".equals(root.getTagName())) {
            throw error(sourceFile, "Wurzelelement muss PAP sein, ist aber " + root.getTagName());
        }
        checkAttributes(sourceFile, root, "name", "version", "versionNummer");
        String papName = requireAttr(sourceFile, root, "name");

        List<PapModel.Variable> variables = new ArrayList<>();
        List<PapModel.Constant> constants = new ArrayList<>();
        List<PapModel.Method> methods = new ArrayList<>();
        List<PapModel.Statement> main = null;

        for (Element section : childElements(root)) {
            switch (section.getTagName()) {
                case "VARIABLES":
                    parseVariables(sourceFile, section, variables);
                    break;
                case "CONSTANTS":
                    parseConstants(sourceFile, section, constants);
                    break;
                case "METHODS":
                    String pendingComment = null;
                    for (Node n = section.getFirstChild(); n != null; n = n.getNextSibling()) {
                        if (n instanceof Comment) {
                            pendingComment = cleanComment(((Comment) n).getData());
                        } else if (n instanceof Element) {
                            Element m = (Element) n;
                            if ("MAIN".equals(m.getTagName())) {
                                checkAttributes(sourceFile, m);
                                if (main != null) {
                                    throw error(sourceFile, "MAIN mehrfach vorhanden");
                                }
                                main = parseBlock(sourceFile, m);
                            } else if ("METHOD".equals(m.getTagName())) {
                                checkAttributes(sourceFile, m, "name");
                                methods.add(new PapModel.Method(requireAttr(sourceFile, m, "name"),
                                        parseBlock(sourceFile, m), pendingComment));
                            } else {
                                throw unknown(sourceFile, m);
                            }
                            pendingComment = null;
                        }
                    }
                    break;
                case "script":
                    ignoreEmptyScript(sourceFile, section);
                    break;
                default:
                    throw unknown(sourceFile, section);
            }
        }
        if (main == null) {
            throw error(sourceFile, "MAIN fehlt");
        }
        validateNames(sourceFile, variables, constants, methods);
        return new PapModel(papName, root.getAttribute("version"), root.getAttribute("versionNummer"),
                className, sourceFile, variables, constants, methods, main);
    }

    /** {@code Lohnsteuer2022AbJuni.xml} → {@code Lohnsteuer2022AbJuni}. */
    public static String classNameFromFileName(String fileName) {
        String base = fileName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) {
            base = base.substring(0, dot);
        }
        StringBuilder sb = new StringBuilder();
        boolean upperNext = true;
        for (int i = 0; i < base.length(); i++) {
            char c = base.charAt(i);
            if (Character.isJavaIdentifierPart(c) && c != '$') {
                sb.append(upperNext ? Character.toUpperCase(c) : c);
                upperNext = false;
            } else {
                upperNext = true;
            }
        }
        if (sb.length() == 0 || !Character.isJavaIdentifierStart(sb.charAt(0))) {
            sb.insert(0, "Pap");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------------------------------

    private void parseVariables(String src, Element variablesEl, List<PapModel.Variable> out) {
        checkAttributes(src, variablesEl);
        for (Element group : childElements(variablesEl)) {
            switch (group.getTagName()) {
                case "INPUTS":
                    checkAttributes(src, group);
                    parseVariableGroup(src, group, "INPUT", PapModel.VariableKind.INPUT, null, out);
                    break;
                case "OUTPUTS":
                    checkAttributes(src, group, "type");
                    String outputType = group.hasAttribute("type") ? group.getAttribute("type") : "STANDARD";
                    parseVariableGroup(src, group, "OUTPUT", PapModel.VariableKind.OUTPUT, outputType, out);
                    break;
                case "INTERNALS":
                    checkAttributes(src, group);
                    parseVariableGroup(src, group, "INTERNAL", PapModel.VariableKind.INTERNAL, null, out);
                    break;
                default:
                    throw unknown(src, group);
            }
        }
    }

    private void parseVariableGroup(String src, Element group, String childTag, PapModel.VariableKind kind,
                                    String outputGroup, List<PapModel.Variable> out) {
        String pendingComment = null;
        for (Node n = group.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Comment) {
                pendingComment = cleanComment(((Comment) n).getData());
            } else if (n instanceof Element) {
                Element e = (Element) n;
                if (!childTag.equals(e.getTagName())) {
                    throw unknown(src, e);
                }
                checkAttributeSet(src, e, VARIABLE_ATTRIBUTES);
                String name = requireAttr(src, e, "name");
                String type = requireType(src, e);
                String def = null;
                if (e.hasAttribute("default")) {
                    def = e.getAttribute("default");
                } else if (e.hasAttribute("defaul")) {
                    // Tippfehler im Original-XML (Lohnsteuer2026.xml, VJAHR)
                    def = e.getAttribute("defaul");
                }
                if (def != null && def.trim().isEmpty()) {
                    def = null;
                }
                out.add(new PapModel.Variable(kind, name, type, def == null ? null : def.trim(),
                        e.hasAttribute("regex_test") ? e.getAttribute("regex_test") : null,
                        e.hasAttribute("regex_transform") ? e.getAttribute("regex_transform") : null,
                        outputGroup, pendingComment));
                pendingComment = null;
            }
        }
    }

    private void parseConstants(String src, Element constantsEl, List<PapModel.Constant> out) {
        checkAttributes(src, constantsEl);
        String pendingComment = null;
        for (Node n = constantsEl.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Comment) {
                pendingComment = cleanComment(((Comment) n).getData());
            } else if (n instanceof Element) {
                Element e = (Element) n;
                if (!"CONSTANT".equals(e.getTagName())) {
                    throw unknown(src, e);
                }
                checkAttributes(src, e, "name", "type", "value");
                String value = requireAttr(src, e, "value").trim();
                out.add(new PapModel.Constant(requireAttr(src, e, "name"), requireType(src, e), value, pendingComment));
                pendingComment = null;
            }
        }
    }

    private List<PapModel.Statement> parseBlock(String src, Element block) {
        List<PapModel.Statement> result = new ArrayList<>();
        for (Node n = block.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Comment) {
                String text = cleanComment(((Comment) n).getData());
                if (!text.isEmpty()) {
                    result.add(new PapModel.Comment(text));
                }
                continue;
            }
            if (!(n instanceof Element)) {
                continue;
            }
            Element e = (Element) n;
            switch (e.getTagName()) {
                case "EVAL":
                    checkAttributes(src, e, "exec");
                    result.add(new PapModel.Eval(requireAttr(src, e, "exec")));
                    break;
                case "EXECUTE":
                    checkAttributes(src, e, "method");
                    result.add(new PapModel.Execute(requireAttr(src, e, "method").trim()));
                    break;
                case "IF":
                    checkAttributes(src, e, "expr");
                    result.add(parseIf(src, e));
                    break;
                default:
                    throw unknown(src, e);
            }
        }
        return result;
    }

    private PapModel.If parseIf(String src, Element ifEl) {
        List<PapModel.Statement> thenBranch = null;
        List<PapModel.Statement> elseBranch = null;
        for (Element child : childElements(ifEl)) {
            if ("THEN".equals(child.getTagName()) && thenBranch == null) {
                checkAttributes(src, child);
                thenBranch = parseBlock(src, child);
            } else if ("ELSE".equals(child.getTagName()) && elseBranch == null) {
                checkAttributes(src, child);
                elseBranch = parseBlock(src, child);
            } else {
                throw unknown(src, child);
            }
        }
        if (thenBranch == null) {
            throw error(src, "IF ohne THEN: " + ifEl.getAttribute("expr"));
        }
        return new PapModel.If(requireAttr(src, ifEl, "expr"), thenBranch, elseBranch);
    }

    private void ignoreEmptyScript(String src, Element script) {
        if (script.hasChildNodes() && !script.getTextContent().trim().isEmpty()) {
            throw error(src, "<script> mit Inhalt wird nicht unterstützt");
        }
    }

    private void validateNames(String src, List<PapModel.Variable> vars, List<PapModel.Constant> consts,
                               List<PapModel.Method> methods) {
        Set<String> fields = new HashSet<>();
        Set<String> accessorKeys = new HashSet<>();
        for (PapModel.Variable v : vars) {
            requireIdentifier(src, v.name());
            if (!fields.add(v.name())) {
                throw error(src, "Variable doppelt deklariert: " + v.name());
            }
            if (v.kind() != PapModel.VariableKind.INTERNAL
                    && !accessorKeys.add(v.name().toLowerCase(java.util.Locale.ROOT))) {
                throw error(src, "Name kollidiert in Setter/Getter (Groß-/Kleinschreibung): " + v.name());
            }
        }
        for (PapModel.Constant c : consts) {
            requireIdentifier(src, c.name());
            if (!fields.add(c.name())) {
                throw error(src, "Konstante kollidiert mit Variable: " + c.name());
            }
        }
        Set<String> methodNames = new HashSet<>();
        for (PapModel.Method m : methods) {
            requireIdentifier(src, m.name());
            if (!methodNames.add(m.name())) {
                throw error(src, "Methode doppelt: " + m.name());
            }
        }
    }

    private static final Set<String> JAVA_KEYWORDS = new HashSet<>(Arrays.asList(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
            "volatile", "while", "true", "false", "null", "var", "_"));

    private void requireIdentifier(String src, String name) {
        boolean ok = !name.isEmpty() && Character.isJavaIdentifierStart(name.charAt(0))
                && !JAVA_KEYWORDS.contains(name);
        for (int i = 1; ok && i < name.length(); i++) {
            ok = Character.isJavaIdentifierPart(name.charAt(i));
        }
        if (!ok) {
            throw error(src, "Kein gültiger Java-Bezeichner: '" + name + "'");
        }
    }

    private String requireType(String src, Element e) {
        String type = requireAttr(src, e, "type").trim();
        if (!SUPPORTED_TYPES.contains(type)) {
            throw error(src, "Nicht unterstützter Typ '" + type + "' bei " + e.getTagName() + " "
                    + e.getAttribute("name"));
        }
        return type;
    }

    private static String requireAttr(String src, Element e, String attr) {
        if (!e.hasAttribute(attr)) {
            throw error(src, "Attribut '" + attr + "' fehlt bei <" + e.getTagName() + ">");
        }
        return e.getAttribute(attr);
    }

    private static void checkAttributes(String src, Element e, String... allowed) {
        checkAttributeSet(src, e, new HashSet<>(Arrays.asList(allowed)));
    }

    private static void checkAttributeSet(String src, Element e, Set<String> allowed) {
        NamedNodeMap attrs = e.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            String name = attrs.item(i).getNodeName();
            if (!allowed.contains(name)) {
                throw error(src, "Unbekanntes Attribut '" + name + "' bei <" + e.getTagName() + ">");
            }
        }
    }

    private static List<Element> childElements(Element parent) {
        List<Element> result = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            if (nodes.item(i) instanceof Element) {
                result.add((Element) nodes.item(i));
            }
        }
        return Collections.unmodifiableList(result);
    }

    static String cleanComment(String raw) {
        String[] lines = raw.replace("\r", "").split("\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(t);
        }
        return sb.toString();
    }

    static byte[] stripBom(byte[] xml) {
        if (xml.length >= 3 && (xml[0] & 0xFF) == 0xEF && (xml[1] & 0xFF) == 0xBB && (xml[2] & 0xFF) == 0xBF) {
            return Arrays.copyOfRange(xml, 3, xml.length);
        }
        return xml;
    }

    private static Document readDocument(byte[] xml, String src) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(false);
            f.setCoalescing(true);
            f.setExpandEntityReferences(false);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder b = f.newDocumentBuilder();
            b.setErrorHandler(null);
            return b.parse(new ByteArrayInputStream(xml));
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new PapParseException(src + ": XML nicht lesbar: " + e.getMessage(), e);
        }
    }

    private static PapParseException unknown(String src, Element e) {
        return error(src, "Nicht unterstütztes Element <" + e.getTagName() + "> unter <"
                + ((Element) e.getParentNode()).getTagName() + ">");
    }

    private static PapParseException error(String src, String message) {
        return new PapParseException(src + ": " + message);
    }
}
