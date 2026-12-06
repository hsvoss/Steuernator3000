package de.steuernator.papcodegen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class PapParserTest {

    private final PapParser parser = new PapParser();

    static byte[] miniPap() throws IOException {
        try (InputStream in = PapParserTest.class.getResourceAsStream("/MiniPap.xml")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private PapModel parse(String xml) {
        return parser.parse(xml.getBytes(StandardCharsets.UTF_8), "Test.xml", "Test");
    }

    @Test
    void parsesHeaderAndVariables() throws IOException {
        PapModel m = parser.parse(miniPap(), "MiniPap.xml", "MiniPap");

        assertThat(m.papName()).isEqualTo("MiniPap2099Big");
        assertThat(m.version()).isEqualTo("1.0");
        assertThat(m.className()).isEqualTo("MiniPap");
        assertThat(m.sourceFile()).isEqualTo("MiniPap.xml");

        List<PapModel.Variable> inputs = m.variablesOfKind(PapModel.VariableKind.INPUT);
        assertThat(names(inputs)).containsExactly("LZZ", "RE4", "f", "X", "KVZ");
        assertThat(inputs.get(0).type()).isEqualTo("int");
        assertThat(inputs.get(0).defaultValue()).isEqualTo("1");
        assertThat(inputs.get(0).comment()).isEqualTo("Lohnzahlungszeitraum");
        assertThat(inputs.get(1).defaultValue()).isNull();
        assertThat(inputs.get(1).regexTest()).isEqualTo("");
        assertThat(inputs.get(2).type()).isEqualTo("double");
        // Tippfehler "defaul" wird als default akzeptiert
        assertThat(inputs.get(3).defaultValue()).isEqualTo("3");
        assertThat(inputs.get(4).regexTest()).isEqualTo("^\\d+$");
        assertThat(inputs.get(4).regexTransform()).isEqualTo("x");

        List<PapModel.Variable> outputs = m.variablesOfKind(PapModel.VariableKind.OUTPUT);
        assertThat(names(outputs)).containsExactly("OUT", "CNT");
        assertThat(outputs.get(0).outputGroup()).isEqualTo("STANDARD");
        assertThat(outputs.get(1).outputGroup()).isEqualTo("DBA");
        assertThat(outputs.get(1).type()).isEqualTo("int");

        assertThat(names(m.variablesOfKind(PapModel.VariableKind.INTERNAL))).containsExactly("TMP");
    }

    @Test
    void parsesConstantsMethodsAndStatements() throws IOException {
        PapModel m = parser.parse(miniPap(), "MiniPap.xml", "MiniPap");

        assertThat(m.constants()).hasSize(2);
        assertThat(m.constants().get(0).type()).isEqualTo("BigDecimal[]");
        assertThat(m.constants().get(0).comment()).isEqualTo("Tabelle");
        assertThat(m.constants().get(1).value()).isEqualTo("new BigDecimal(2)");

        assertThat(m.main()).hasSize(2);
        assertThat(m.main().get(0)).isInstanceOf(PapModel.Execute.class);
        assertThat(((PapModel.Execute) m.main().get(0)).method()).isEqualTo("CALC");
        assertThat(((PapModel.Eval) m.main().get(1)).exec()).isEqualTo("CNT = X + 1;");

        assertThat(m.methods()).hasSize(2);
        PapModel.Method calc = m.methods().get(0);
        assertThat(calc.name()).isEqualTo("CALC");
        assertThat(calc.comment()).isEqualTo("Berechnung, PAP Seite 1");
        // Kommentare direkt unter IF (zwischen IF und THEN) werden ignoriert
        PapModel.If anIf = (PapModel.If) calc.body().get(0);
        assertThat(anIf.expr()).isEqualTo("LZZ == 1");
        assertThat(anIf.thenBranch()).hasSize(2);
        assertThat(anIf.elseBranch()).hasSize(1);
        PapModel.If nested = (PapModel.If) anIf.elseBranch().get(0);
        // Entities werden vom XML-Parser aufgelöst
        assertThat(nested.expr()).isEqualTo("RE4.compareTo(BigDecimal.ZERO) > 0 && LZZ < 5");
        assertThat(nested.elseBranch()).isNull();

        PapModel.Method empty = m.methods().get(1);
        assertThat(empty.body()).hasSize(1);
        assertThat(empty.body().get(0)).isInstanceOf(PapModel.Comment.class);
    }

    @Test
    void toleratesUtf8Bom() throws IOException {
        byte[] xml = miniPap();
        byte[] withBom = new byte[xml.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(xml, 0, withBom, 3, xml.length);

        assertThat(parser.parse(withBom, "Bom.xml", "Bom").papName()).isEqualTo("MiniPap2099Big");
    }

    @Test
    void rejectsUnknownElement() {
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><METHODS><MAIN><LOOP/></MAIN></METHODS></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("LOOP");
    }

    @Test
    void rejectsUnknownAttribute() {
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><VARIABLES><INPUTS>"
                + "<INPUT name=\"A\" type=\"int\" foo=\"1\"/></INPUTS></VARIABLES>"
                + "<METHODS><MAIN/></METHODS></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("foo");
    }

    @Test
    void rejectsUnsupportedType() {
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><VARIABLES><INPUTS>"
                + "<INPUT name=\"A\" type=\"String\"/></INPUTS></VARIABLES>"
                + "<METHODS><MAIN/></METHODS></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("String");
    }

    @Test
    void rejectsScriptWithContentAndMissingMain() {
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><METHODS><MAIN/></METHODS><script>alert(1)</script></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("script");
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><METHODS/></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("MAIN");
    }

    @Test
    void rejectsDuplicateVariableAndKeywordNames() {
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><VARIABLES><INPUTS>"
                + "<INPUT name=\"A\" type=\"int\"/><INPUT name=\"A\" type=\"int\"/></INPUTS></VARIABLES>"
                + "<METHODS><MAIN/></METHODS></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("doppelt");
        assertThatThrownBy(() -> parse("<PAP name=\"x\"><VARIABLES><INTERNALS>"
                + "<INTERNAL name=\"new\" type=\"int\"/></INTERNALS></VARIABLES>"
                + "<METHODS><MAIN/></METHODS></PAP>"))
                .isInstanceOf(PapParseException.class)
                .hasMessageContaining("new");
    }

    @Test
    void derivesClassNameFromFileName() {
        assertThat(PapParser.classNameFromFileName("Lohnsteuer2022AbJuni.xml")).isEqualTo("Lohnsteuer2022AbJuni");
        assertThat(PapParser.classNameFromFileName("lohnsteuer-2027.xml")).isEqualTo("Lohnsteuer2027");
        assertThat(PapParser.classNameFromFileName("2027.xml")).isEqualTo("Pap2027");
    }

    /** Alle echten PAP-Dateien des Repos müssen sich parsen lassen. */
    @Test
    void parsesAllRepositoryPaps() throws IOException {
        Path dir = Paths.get("..", "tax-engine", "src", "main", "pap");
        Assumptions.assumeTrue(Files.isDirectory(dir), "PAP-Verzeichnis nicht gefunden: " + dir.toAbsolutePath());
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.xml")) {
            for (Path p : ds) {
                files.add(p);
            }
        }
        assertThat(files).isNotEmpty();
        for (Path p : files) {
            PapModel m = parser.parse(p);
            assertThat(m.variablesOfKind(PapModel.VariableKind.INPUT)).as(p.toString()).isNotEmpty();
            assertThat(names(m.variablesOfKind(PapModel.VariableKind.OUTPUT))).as(p.toString())
                    .contains("LSTLZZ", "SOLZLZZ", "BK");
            assertThat(m.main()).as(p.toString()).isNotEmpty();
        }
    }

    private static List<String> names(List<PapModel.Variable> vars) {
        List<String> result = new ArrayList<>();
        for (PapModel.Variable v : vars) {
            result.add(v.name());
        }
        return result;
    }
}
