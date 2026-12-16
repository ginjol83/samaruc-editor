package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;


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
        projectRoot = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        toolchainsRoot = RealBuild.toolchainsRoot();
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
        RealBuild.Result result = RealBuild.run(toolchainsRoot, source, workDir.toFile(),
            RealBuild.config(buildCase.settings()), buildCase.compiler());

        assertEquals(0, result.exitCode(), () -> "la compilación falló\n" + result.describe());
        assertTrue(hasNonEmptyFile(result.plan().outputDirectory()),
            () -> "no se generó nada en " + result.plan().outputDirectory() + "\n" + result.describe());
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

}
