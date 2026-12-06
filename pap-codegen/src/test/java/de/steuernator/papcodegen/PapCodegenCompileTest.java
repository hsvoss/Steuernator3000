package de.steuernator.papcodegen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Ende-zu-Ende: XML → Java → javac (--release 11) → Ausführung. Die Laufzeittypen {@code Pap} und
 * {@code PapValues} aus tax-engine werden hier durch Minimal-Stubs ersetzt.
 */
class PapCodegenCompileTest {

    private static final String PAP_STUB = "package de.steuernator.taxengine.pap;\n"
            + "import java.math.BigDecimal; import java.util.Set;\n"
            + "public interface Pap { String papName(); Set<String> inputNames();"
            + " void setInput(String name, Object value); void calculate();"
            + " BigDecimal getOutput(String name); Set<String> outputNames(); }\n";

    private static final String VALUES_STUB = "package de.steuernator.taxengine.pap;\n"
            + "import java.math.BigDecimal;\n"
            + "public final class PapValues {\n"
            + " public static int toInt(String n, Object v) { return ((Number) v).intValue(); }\n"
            + " public static long toLong(String n, Object v) { return ((Number) v).longValue(); }\n"
            + " public static double toDouble(String n, Object v) { return ((Number) v).doubleValue(); }\n"
            + " public static BigDecimal toBigDecimal(String n, Object v) {"
            + "  return v instanceof BigDecimal ? (BigDecimal) v : new BigDecimal(v.toString()); }\n"
            + "}\n";

    @TempDir
    Path tmp;

    @Test
    void generatedCodeCompilesWithRelease11AndRuns() throws Exception {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        Assumptions.assumeTrue(javac != null, "Kein JDK-Compiler verfügbar");

        Path in = Files.createDirectories(tmp.resolve("xml"));
        Files.write(in.resolve("MiniPap.xml"), PapParserTest.miniPap());
        Files.write(in.resolve("README.md"), "kein XML".getBytes(StandardCharsets.UTF_8));
        Path src = Files.createDirectories(tmp.resolve("src"));
        List<Path> generated = new PapCodegen().generate(in, src, "com.example.gen");
        assertThat(generated).hasSize(2);
        assertThat(generated.get(1).getFileName().toString()).isEqualTo("GeneratedPaps.java");

        Path runtime = Files.createDirectories(src.resolve("de/steuernator/taxengine/pap"));
        Files.write(runtime.resolve("Pap.java"), PAP_STUB.getBytes(StandardCharsets.UTF_8));
        Files.write(runtime.resolve("PapValues.java"), VALUES_STUB.getBytes(StandardCharsets.UTF_8));

        Path classes = Files.createDirectories(tmp.resolve("classes"));
        List<String> args = new ArrayList<>();
        args.add("--release");
        args.add("11");
        args.add("-encoding");
        args.add("UTF-8");
        args.add("-d");
        args.add(classes.toString());
        for (Path p : generated) {
            args.add(p.toString());
        }
        args.add(runtime.resolve("Pap.java").toString());
        args.add(runtime.resolve("PapValues.java").toString());
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int rc = javac.run(null, null, err, args.toArray(new String[0]));
        assertThat(rc).as(err.toString("UTF-8")).isZero();

        try (URLClassLoader cl = new URLClassLoader(new URL[] {classes.toUri().toURL()}, null)) {
            Class<?> factory = cl.loadClass("com.example.gen.GeneratedPaps");
            Method create = factory.getMethod("create", String.class);

            Object pap = create.invoke(null, "MiniPap");
            Class<?> papIf = cl.loadClass("de.steuernator.taxengine.pap.Pap");
            Method setInput = papIf.getMethod("setInput", String.class, Object.class);
            Method calculate = papIf.getMethod("calculate");
            Method getOutput = papIf.getMethod("getOutput", String.class);

            assertThat(papIf.getMethod("papName").invoke(pap)).isEqualTo("MiniPap2099Big");
            assertThat(new ArrayList<Object>((Set<?>) papIf.getMethod("inputNames").invoke(pap)))
                    .containsExactly("LZZ", "RE4", "f", "X", "KVZ");

            // LZZ=1: OUT = floor(RE4 * 0.5 * f)
            setInput.invoke(pap, "RE4", new BigDecimal("1001"));
            setInput.invoke(pap, "f", 1.0);
            calculate.invoke(pap);
            assertThat(getOutput.invoke(pap, "OUT")).isEqualTo(new BigDecimal("500"));
            assertThat(getOutput.invoke(pap, "CNT")).isEqualTo(BigDecimal.valueOf(4));

            // LZZ=2: OUT = RE4 * 2 (verschachteltes IF im ELSE)
            Object pap2 = create.invoke(null, "MiniPap");
            setInput.invoke(pap2, "LZZ", 2);
            setInput.invoke(pap2, "RE4", 7);
            calculate.invoke(pap2);
            assertThat(getOutput.invoke(pap2, "OUT")).isEqualTo(BigDecimal.valueOf(14));

            // typisierte BMF-Setter/Getter
            Object pap3 = create.invoke(null, "MiniPap");
            pap3.getClass().getMethod("setRe4", BigDecimal.class).invoke(pap3, new BigDecimal("10"));
            calculate.invoke(pap3);
            assertThat(pap3.getClass().getMethod("getOut").invoke(pap3)).isEqualTo(new BigDecimal("5"));

            assertThatThrownBy(() -> invoke(setInput, pap, "NOPE", 1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("NOPE");
            assertThatThrownBy(() -> invoke(getOutput, pap, "NOPE"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void failsOnMissingInputDirectory() {
        assertThatThrownBy(() -> new PapCodegen().generate(tmp.resolve("missing"), tmp, "a.b"))
                .isInstanceOf(IOException.class);
    }

    private static Object invoke(Method m, Object target, Object... args) throws Throwable {
        try {
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
