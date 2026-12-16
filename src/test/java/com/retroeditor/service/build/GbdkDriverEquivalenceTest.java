package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * El driver de Samaruc para GBDK debe producir la <b>misma ROM, byte a byte</b>, que {@code lcc}.
 * Si una versión nueva de GBDK cambia lo que hace lcc, este test falla: hay que actualizar
 * {@code /gbdk/platform-gb.properties} o el reparto de opciones de {@code GbdkOptions}.
 */
class GbdkDriverEquivalenceTest {

    private static Path toolchainsRoot;
    private static Path projectRoot;

    @TempDir
    Path workDir;

    record Case(String name, String source, Map<String, String> settings) {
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

    static Stream<Case> cases() {
        return Stream.of(
            new Case("plantilla", "template:gb_main.c", Map.of()),
            new Case("optimizar velocidad", "template:gb_main.c", Map.of("gbdk_opt_speed", "true")),
            new Case("optimizar tamaño", "template:gb_main.c", Map.of("gbdk_opt_size", "true")),
            new Case("nivel -O2", "template:gb_main.c", Map.of("gbdk_opt_level", "-O2")),
            new Case("defines e includes", "template:gb_main.c",
                Map.of("gbdk_defines", "FOO=1, BAR", "gbdk_includes", "inc")),
            new Case("autobank + MBC + color", "template:gb_main.c",
                Map.of("gbdk_extra_args", "-Wl-yt0x1B -autobank -Wm-yC")),
            new Case("cabecera de makebin", "template:gb_main.c",
                Map.of("gbdk_extra_args", "-Wm-yn\"SAMARUC\" -Wm-yk01 -Wm-yc")),
            new Case("debug y mapa", "template:gb_main.c", Map.of("gbdk_extra_args", "-debug -Wl-m")),
            new Case("plantilla asm", "template:gb_asm_main.asm", Map.of()),
            new Case("sample ejemploGB", "sample:GameBoy/ejemploGB.c", Map.of()),
            new Case("sample hello asm", "sample:GameBoy/hello_gb.asm", Map.of())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void driverBuildsTheSameRomAsLcc(Case buildCase) throws Exception {
        byte[] withLcc = build(buildCase, CompileCommandService.GBDK_DRIVER_LCC, true);
        byte[] withDriver = build(buildCase, CompileCommandService.GBDK_DRIVER_SAMARUC, false);
        assertArrayEquals(withLcc, withDriver, "la ROM del driver no es idéntica a la de lcc");
    }

    private byte[] build(Case buildCase, String driver, boolean expectLcc) throws Exception {
        Path project = Files.createDirectories(workDir.resolve(driver));
        File source = copySource(buildCase.source(), project);
        Map<String, String> settings = new LinkedHashMap<>(buildCase.settings());
        settings.put(CompileCommandService.GBDK_DRIVER_KEY, driver);

        RealBuild.Result result = RealBuild.run(toolchainsRoot, source, project.toFile(),
            RealBuild.config(settings), CompileCommandService.COMPILER_GBDK);
        boolean usedLcc = result.plan().commands().get(0).get(0).toLowerCase().contains("lcc");
        assertEquals(expectLcc, usedLcc, () -> "se esperaba " + (expectLcc ? "lcc" : "el driver") + "\n" + result.describe());
        assertEquals(0, result.exitCode(), () -> driver + ": la compilación falló\n" + result.describe());

        String base = source.getName().replaceFirst("\\.[^.]+$", "");
        Path rom = result.plan().outputDirectory().toPath().resolve(base + ".gb");
        assertTrue(Files.isRegularFile(rom), () -> driver + ": no se generó " + rom + "\n" + result.describe());
        return Files.readAllBytes(rom);
    }

    private File copySource(String source, Path project) throws IOException {
        Path srcDir = Files.createDirectories(project.resolve("src"));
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
}
