package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.retroeditor.service.build.RunTargetService.Platform;

/**
 * Proyectos de varios ficheros con {@code samaruc.json}: {@code main.c} llama a una función de
 * {@code helper.c}, así que solo enlaza si se compilan las dos. Compila de verdad con los devkits
 * y comprueba que "Ejecutar" encuentra el programa por el nombre del proyecto.
 */
class ProjectBuildIntegrationTest {

    private static Path toolchainsRoot;

    @TempDir
    Path workDir;

    record Case(String name, String compiler, Platform platform, String z88dkProfile, Map<String, String> settings) {
        @Override
        public String toString() {
            return name;
        }
    }

    @BeforeAll
    static void requireBundledToolchains() {
        toolchainsRoot = RealBuild.toolchainsRoot();
    }

    static Stream<Case> cases() {
        return Stream.of(
            new Case("game boy (driver)", CompileCommandService.COMPILER_GBDK, Platform.GAMEBOY, null, Map.of()),
            new Case("game boy (lcc)", CompileCommandService.COMPILER_GBDK, Platform.GAMEBOY, null,
                Map.of(CompileCommandService.GBDK_DRIVER_KEY, CompileCommandService.GBDK_DRIVER_LCC)),
            new Case("spectrum", "z88dk", Platform.SPECTRUM, "spectrum", Map.of("z88dk_profile", "spectrum")),
            new Case("cpc", "z88dk", Platform.CPC, "cpc", Map.of("z88dk_profile", "cpc")),
            new Case("msx", "z88dk", Platform.MSX, "msx", Map.of("z88dk_profile", "msx")),
            new Case("master system", "z88dk", Platform.SMS, "sms", Map.of("z88dk_profile", "sms")),
            new Case("c64", CompileCommandService.COMPILER_CC65, Platform.C64, null, Map.of("cc65_target", "c64")),
            new Case("atari", CompileCommandService.COMPILER_CC65, Platform.ATARI, null, Map.of("cc65_target", "atari")),
            new Case("nes", CompileCommandService.COMPILER_CC65, Platform.NES, null, Map.of("cc65_target", "nes"))
        );
    }

    private File createProject(String name) throws IOException {
        Path project = Files.createDirectories(workDir.resolve(name));
        Files.writeString(project.resolve(ProjectBuildService.PROJECT_FILE), ProjectBuildService.defaultProjectFile("juego"));
        Path src = Files.createDirectories(project.resolve("src"));
        Files.writeString(src.resolve("helper.h"), "int helper(int x);\n");
        Files.writeString(src.resolve("helper.c"), "#include \"helper.h\"\nint helper(int x) { return x * 2 + 1; }\n");
        Files.writeString(src.resolve("main.c"), String.join("\n",
            "#include \"helper.h\"",
            "volatile int result;",
            "int main(void) {",
            "    result = helper(20);",
            // Sin return tras el bucle: sccz80 (z88dk) falla con "undefined symbol: i_2"
            // si hay código inalcanzable después de for (;;) { }.
            "    while (1) { }",
            "}", ""));
        return project.toFile();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void compilesEverySourceAndRunFindsTheProgram(Case buildCase) throws Exception {
        File project = createProject("p");
        File main = new File(project, "src/main.c");

        RealBuild.Result result = RealBuild.run(toolchainsRoot, main, project,
            RealBuild.config(buildCase.settings()), buildCase.compiler());
        assertEquals(0, result.exitCode(), () -> "la compilación falló\n" + result.describe());

        RunTargetService run = new RunTargetService(new BuildArtifactService(),
            new CompileCommandService(new ToolchainLocator(toolchainsRoot, true, null)), new CpcDiskImageService());
        RunTargetService.Resolution resolution = run.resolveArtifact(buildCase.platform(), main, project,
            buildCase.z88dkProfile());
        RunTargetService.Found found = assertInstanceOf(RunTargetService.Found.class, resolution,
            () -> "Ejecutar no encuentra el programa: " + resolution + "\n" + result.describe());
        String artifact = found.target().artifact().getName().toLowerCase();
        // En CPC el nombre se normaliza y se acorta (CpcDiskImageService): "juego" → "JUEG".
        String expected = buildCase.platform() == Platform.CPC ? "jueg." : "juego.";
        assertTrue(artifact.startsWith(expected), () -> "se esperaba el nombre del proyecto: " + artifact);
    }

    @Test
    void gameBoyDriverOnlyRecompilesWhatChanged() throws Exception {
        File project = createProject("inc");
        File main = new File(project, "src/main.c");
        File helperC = new File(project, "src/helper.c");
        File helperH = new File(project, "src/helper.h");

        RealBuild.Result first = build(project, main, Map.of());
        assertEquals(2, compileSteps(first), first::describe);

        RealBuild.Result untouched = build(project, main, Map.of());
        assertEquals(0, compileSteps(untouched), untouched::describe);

        touchLater(helperC);
        RealBuild.Result oneChanged = build(project, main, Map.of());
        assertEquals(1, compileSteps(oneChanged), oneChanged::describe);

        touchLater(helperH);
        RealBuild.Result headerChanged = build(project, main, Map.of());
        assertEquals(2, compileSteps(headerChanged), headerChanged::describe);

        RealBuild.Result otherOptions = build(project, main, Map.of("gbdk_opt_size", "true"));
        assertEquals(2, compileSteps(otherOptions), otherOptions::describe);
    }

    private RealBuild.Result build(File project, File main, Map<String, String> settings) throws Exception {
        RealBuild.Result result = RealBuild.run(toolchainsRoot, main, project,
            RealBuild.config(new LinkedHashMap<>(settings)), CompileCommandService.COMPILER_GBDK);
        assertEquals(0, result.exitCode(), result::describe);
        assertTrue(new File(project, "out/juego.gb").isFile(), result::describe);
        return result;
    }

    private static long compileSteps(RealBuild.Result result) {
        List<List<String>> commands = result.plan().commands();
        return commands.stream().filter(c -> new File(c.get(0)).getName().startsWith("sdcc")).count();
    }

    /** Fecha posterior a la de cualquier objeto ya generado (la resolución del disco puede ser de 1-2 s). */
    private static void touchLater(File file) {
        assertTrue(file.setLastModified(System.currentTimeMillis() + 5_000));
    }
}
