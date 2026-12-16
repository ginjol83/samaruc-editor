package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.retroeditor.model.ConfigModel;

/**
 * Compila de verdad, con los devkits de {@code libs/}, las plantillas y samples que ofrece
 * Samaruc, por el mismo camino que el botón Compilar: {@link CompileCommandService} genera
 * el comando y {@link CompilationRunner} lo ejecuta.
 *
 * <p>Sirve para dos cosas: detectar opciones que rompen la compilación (como
 * {@code --opt-code-speed} en GBDK, que colgaba el enlazador) y, ejecutado contra el paquete
 * de release, detectar ficheros que la poda de {@code scripts/release-prune.txt} no debía
 * quitar. La raíz con {@code libs/} se elige con {@code -Dsamaruc.toolchains.root=...}
 * (por defecto, la del proyecto). Solo corre en Windows: los devkits integrados son .exe.</p>
 */
class ToolchainBuildIntegrationTest {

    private static final long TIMEOUT_SECONDS = 180;

    private static Path toolchainsRoot;
    private static Path projectRoot;

    @TempDir
    Path workDir;

    /** Un caso: fuente (plantilla o sample), compilador y ajustes de configuración. */
    record BuildCase(String name, String source, String compiler, Map<String, String> settings) {
        @Override
        public String toString() {
            return name;
        }
    }

    @BeforeAll
    static void requireBundledToolchains() {
        Assumptions.assumeTrue(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"),
            "los devkits integrados son ejecutables de Windows");
        projectRoot = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        String explicitRoot = System.getProperty("samaruc.toolchains.root");
        toolchainsRoot = Path.of(explicitRoot != null ? explicitRoot : projectRoot.toString())
            .toAbsolutePath().normalize();
        boolean present = Files.isDirectory(toolchainsRoot.resolve("libs/devkits"));
        if (explicitRoot != null) {
            // Pedido expresamente (CI de release): sin devkits es un error, no un test omitido.
            assertTrue(present, "no hay libs/devkits en " + toolchainsRoot);
        }
        Assumptions.assumeTrue(present, "no hay libs/devkits en " + toolchainsRoot);
    }

    static Stream<BuildCase> cases() {
        String t = "template:";
        String s = "sample:";
        return Stream.of(
            // Game Boy (GBDK): plantilla con cada opción de optimización de Configuración.
            gbdk("gb plantilla", t + "gb_main.c"),
            gbdk("gb plantilla -O2", t + "gb_main.c", "gbdk_opt_level", "-O2"),
            gbdk("gb plantilla opt velocidad", t + "gb_main.c", "gbdk_opt_speed", "true"),
            gbdk("gb plantilla opt tamaño", t + "gb_main.c", "gbdk_opt_size", "true"),
            gbdk("gb plantilla asm", t + "gb_asm_main.asm"),
            gbdk("gb sample ejemploGB", s + "GameBoy/ejemploGB.c"),
            gbdk("gb sample hello asm", s + "GameBoy/hello_gb.asm"),
            // z88dk: un perfil por máquina.
            z88dk("zx plantilla", t + "zx_main.c", "spectrum"),
            z88dk("zx plantilla asm", t + "zx_asm_main.asm", "spectrum"),
            z88dk("zx sample ejemploZX (classic)", s + "ZXSpectrum/ejemploZX.c", "spectrum",
                "z88dk_clib_option", "default"),
            z88dk("zx sample puntoZX (classic)", s + "ZXSpectrum/puntoZX.c", "spectrum",
                "z88dk_clib_option", "default"),
            z88dk("zx sample hello asm", s + "ZXSpectrum/hello_zx.asm", "spectrum"),
            z88dk("cpc plantilla", t + "cpc_main.c", "cpc"),
            z88dk("cpc sample hello (printf)", s + "CPC/hello_cpc.c", "cpc"),
            z88dk("cpc sample minimal", s + "CPC/minimal_cpc.c", "cpc"),
            z88dk("msx plantilla", t + "msx_main.c", "msx"),
            z88dk("sms plantilla", t + "sms_main.c", "sms"),
            z88dk("sms plantilla asm", t + "sms_main.asm", "sms"),
            z88dk("gg plantilla", t + "gg_main.c", "gg"),
            z88dk("gg plantilla asm", t + "sms_main.asm", "gg"),
            // cc65.
            cc65("c64 plantilla", t + "c64_main.c", "c64"),
            cc65("atari plantilla", t + "cc65_main.c", "atari"),
            cc65("atari plantilla asm", t + "atari_asm_main.asm", "atari"),
            cc65("atari sample hello", s + "Atari/hello_atari.c", "atari"),
            cc65("nes plantilla", t + "nes_main.c", "nes")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void compilesWithTheBundledToolchain(BuildCase buildCase) throws Exception {
        File source = copySource(buildCase.source());
        ConfigModel config = new ConfigModel();
        // Sin rutas propias: se usan las copias integradas de libs/.
        config.setConfigProperty("spectrum_bin", "");
        config.setConfigProperty("cc65_bin", "");
        buildCase.settings().forEach(config::setConfigProperty);

        ToolchainLocator toolchains = new ToolchainLocator(toolchainsRoot, true, null);
        CompileCommandService service = new CompileCommandService(toolchains);
        CompilePlan plan = service.plan(source, workDir.toFile(), config, buildCase.compiler());
        CompilePlan.Ready ready = assertInstanceOf(CompilePlan.Ready.class, plan,
            () -> "no se pudo preparar la compilación: " + plan);

        // Como BuildController.ensureOutputDirectory antes de compilar.
        Files.createDirectories(ready.outputDirectory().toPath());
        List<String> output = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger exitCode = new AtomicInteger(Integer.MIN_VALUE);
        CountDownLatch done = new CountDownLatch(1);
        CompilationRunner runner = new CompilationRunner();
        runner.start(new CompilationRunner.Job(
                ready.commands(),
                ready.workingDirectory(),
                toolchains.compilerPathPrepend(buildCase.compiler(), config),
                Map.of()),
            "toolchain-test", new CompilationRunner.Listener() {
                @Override public void onLine(String line) { output.add(line); }
                @Override public void onFinished(int code) { exitCode.set(code); }
                @Override public void onFailed(Exception error) { output.add("ERROR: " + error); }
                @Override public void onCompleted() { done.countDown(); }
            });

        if (!done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            runner.cancel();
            fail("la compilación no terminó en " + TIMEOUT_SECONDS + " s (¿se quedó esperando entrada?)\n"
                + describe(ready, output));
        }
        assertEquals(0, exitCode.get(), () -> "la compilación falló\n" + describe(ready, output));
        assertTrue(hasNonEmptyFile(ready.outputDirectory()),
            () -> "no se generó nada en " + ready.outputDirectory() + "\n" + describe(ready, output));
    }

    // ---- casos ----

    private static BuildCase gbdk(String name, String source, String... settings) {
        return new BuildCase(name, source, CompileCommandService.COMPILER_GBDK, settings(settings));
    }

    private static BuildCase z88dk(String name, String source, String profile, String... settings) {
        Map<String, String> all = settings(settings);
        all.put("z88dk_profile", profile);
        return new BuildCase(name, source, "z88dk", all);
    }

    private static BuildCase cc65(String name, String source, String target) {
        return new BuildCase(name, source, CompileCommandService.COMPILER_CC65, Map.of("cc65_target", target));
    }

    private static Map<String, String> settings(String... keyValues) {
        Map<String, String> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) map.put(keyValues[i], keyValues[i + 1]);
        return map;
    }

    // ---- utilidades ----

    /** Copia la plantilla (del classpath) o el sample (de {@code samples/}) a un proyecto temporal. */
    private File copySource(String source) throws IOException {
        Path srcDir = Files.createDirectories(workDir.resolve("src"));
        if (source.startsWith("template:")) {
            String name = source.substring("template:".length());
            Path target = srcDir.resolve(name);
            try (InputStream in = getClass().getResourceAsStream("/templates/" + name)) {
                if (in == null) fail("no existe la plantilla " + name);
                Files.copy(in, target);
            }
            return target.toFile();
        }
        Path sample = projectRoot.resolve("samples").resolve(source.substring("sample:".length()));
        Path target = srcDir.resolve(sample.getFileName());
        Files.copy(sample, target);
        return target.toFile();
    }

    private static boolean hasNonEmptyFile(File dir) throws IOException {
        if (dir == null || !dir.isDirectory()) return false;
        try (Stream<Path> files = Files.walk(dir.toPath())) {
            return files.anyMatch(p -> Files.isRegularFile(p) && p.toFile().length() > 0);
        }
    }

    private static String describe(CompilePlan.Ready ready, List<String> output) {
        StringBuilder sb = new StringBuilder();
        for (List<String> command : ready.commands()) {
            sb.append("> ").append(CompileCommandService.formatCommandForDisplay(command)).append('\n');
        }
        List<String> copy = new ArrayList<>(output);
        copy.subList(0, Math.max(0, copy.size() - 30)).clear();
        copy.forEach(line -> sb.append(line).append('\n'));
        return sb.toString();
    }
}
