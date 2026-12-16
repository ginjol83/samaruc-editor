package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.model.ConfigModel;

/**
 * Tests de caracterización: fijan la línea de comandos exacta que se generaba en
 * {@code BuildController.onCompilar} antes de extraerla, con la configuración por
 * defecto de un usuario nuevo y las variantes que cambian argumentos.
 */
class CompileCommandServiceTest {

    @TempDir
    Path base;

    private File project;
    private File out;
    private CompileCommandService service;

    @BeforeEach
    void setUp() throws IOException {
        // libs/ falso con los toolchains integrados (Windows).
        touch("libs/devkits/z88dk/bin/zcc.exe");
        touch("libs/devkits/z88dk/libsrc/target/cpc/fcntl/writebyte.c");
        touch("libs/devkits/gbdk/bin/lcc.exe");
        touch("libs/devkits/cc65/bin/cl65.exe");
        touch("libs/devkits/cc65/cfg/atari-asm-xex.cfg");
        Files.createDirectories(base.resolve("libs/devkits/cc65/asminc"));

        project = Files.createDirectories(base.resolve("project")).toFile();
        out = new File(project, "out");
        service = new CompileCommandService(new ToolchainLocator(base, true, Set.of("gcc")::contains));
    }

    private File touch(String relative) throws IOException {
        Path file = base.resolve(relative);
        Files.createDirectories(file.getParent());
        if (!Files.exists(file)) Files.createFile(file);
        return file.toFile();
    }

    private File source(String name) throws IOException {
        return touch("project/src/" + name);
    }

    private static ConfigModel config(String... keyValues) {
        ConfigModel config = new ConfigModel();
        // Sin ruta propia de z88dk: se usa la copia integrada del libs/ falso.
        config.setConfigProperty("spectrum_bin", "");
        for (int i = 0; i < keyValues.length; i += 2) {
            config.setConfigProperty(keyValues[i], keyValues[i + 1]);
        }
        return config;
    }

    private String lib(String relative) {
        return base.resolve(relative).toFile().getAbsolutePath();
    }

    private String outFile(String name) {
        return new File(out, name).getAbsolutePath();
    }

    private CompilePlan.Ready ready(CompilePlan plan) {
        return assertInstanceOf(CompilePlan.Ready.class, plan);
    }

    private List<String> singleCommand(CompilePlan plan) {
        CompilePlan.Ready ready = ready(plan);
        assertEquals(1, ready.commands().size());
        assertTrue(ready.nativeBuild().isEmpty());
        return ready.commands().get(0);
    }

    // ---- Carpeta de salida ----

    @Test
    void outputDirectoryIsProjectOutThenSourceOut() throws IOException {
        File src = source("main.c");
        assertEquals(out, service.outputDirectory(src, project));
        assertEquals(new File(src.getParentFile(), "out"), service.outputDirectory(src, null));
        assertEquals(new File(src.getParentFile(), "out"), service.outputDirectory(src, new File(base.toFile(), "missing")));
    }

    @Test
    void readyPlanCarriesWorkingAndOutputDirectories() throws IOException {
        File src = source("main.c");
        CompilePlan.Ready ready = ready(service.plan(src, project, config(), "GBDK"));
        assertEquals(src.getParentFile(), ready.workingDirectory());
        assertEquals(out, ready.outputDirectory());
    }

    // ---- z88dk: Spectrum ----

    @Test
    void spectrumCWithDefaults() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+zx",
            "-clib=new", "-pragma-define:CRT_ORG_CODE=32768",
            "-o", outFile("main"), src.getAbsolutePath(), "-create-app"
        ), singleCommand(service.plan(src, project, config(), "z88dk")));
    }

    @Test
    void spectrumCWithUserOptions() throws IOException {
        File src = source("game.c");
        ConfigModel cfg = config(
            "z88dk_target", "zx",
            "z88dk_clib_option", "sdcc_iy",
            "z88dk_use_pragma_crt_org_code_32768", "false",
            "z88dk_create_app", "false",
            "z88dk_defines", "DEBUG,LEVEL=2",
            "z88dk_includes", "inc;lib/inc",
            "z88dk_extra_args", "-v \"-pragma-include:zpragma.inc\""
        );
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+zx",
            "-clib=sdcc_iy",
            "-DDEBUG", "-DLEVEL=2", "-Iinc", "-Ilib/inc", "-v", "-pragma-include:zpragma.inc",
            "-o", outFile("game"), src.getAbsolutePath()
        ), singleCommand(service.plan(src, project, cfg, "Spectrum")));
    }

    @Test
    void spectrumClibNoneOmitsTheArgument() throws IOException {
        File src = source("main.c");
        List<String> cmd = singleCommand(service.plan(src, project, config("z88dk_clib_option", "none"), "z88dk"));
        assertTrue(cmd.stream().noneMatch(arg -> arg.startsWith("-clib")), cmd.toString());
    }

    @Test
    void spectrumAssembly() throws IOException {
        File src = source("intro.asm");
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+zx", "-startup=0",
            "-o", outFile("intro"), src.getAbsolutePath(), "-create-app"
        ), singleCommand(service.plan(src, project, config(), "z88dk")));
    }

    // ---- z88dk: CPC, SMS, Game Gear, MSX ----

    @Test
    void cpcUsesDskSubtypeDefaultClibShortNameAndSupportSource() throws IOException {
        File src = source("my_game.c");
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+cpc",
            "-subtype=dsk", "-clib=default",
            "-o", outFile("MYGA"),
            lib("libs/devkits/z88dk/libsrc/target/cpc/fcntl/writebyte.c"),
            src.getAbsolutePath(), "-create-app"
        ), singleCommand(service.plan(src, project, config("z88dk_profile", "cpc"), "z88dk")));
    }

    @Test
    void cpcRespectsSubtypeGivenInExtraArgs() throws IOException {
        File src = source("demo.c");
        List<String> cmd = singleCommand(service.plan(src, project,
            config("z88dk_profile", "cpc", "z88dk_cpc_extra_args", "-subtype=cpm"), "z88dk"));
        assertEquals(1, cmd.stream().filter(arg -> arg.startsWith("-subtype")).count(), cmd.toString());
        assertTrue(cmd.contains("-subtype=cpm"));
    }

    @Test
    void cpcAssemblyIsCompiledAsCNotAsSpectrumAssembly() throws IOException {
        File src = source("demo.asm");
        List<String> cmd = singleCommand(service.plan(src, project, config("z88dk_profile", "cpc"), "z88dk"));
        assertTrue(!cmd.contains("-startup=0") && cmd.contains("-subtype=dsk"), cmd.toString());
    }

    @Test
    void masterSystem() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+sms", "-clib=default",
            "-o", outFile("main"), src.getAbsolutePath(), "-create-app"
        ), singleCommand(service.plan(src, project, config("z88dk_profile", "sms"), "z88dk")));
    }

    @Test
    void gameGearUsesSmsTargetWithGamegearSubtype() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+sms", "-subtype=gamegear", "-clib=default",
            "-o", outFile("main"), src.getAbsolutePath(), "-create-app"
        ), singleCommand(service.plan(src, project, config("z88dk_profile", "gg"), "z88dk")));
    }

    @Test
    void msxUsesRomSubtype() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/z88dk/bin/zcc.exe"), "+msx", "-subtype=rom", "-clib=default",
            "-o", outFile("main"), src.getAbsolutePath(), "-create-app"
        ), singleCommand(service.plan(src, project, config("z88dk_profile", "msx"), "z88dk")));
    }

    @Test
    void configuredZ88dkWithZccWinsOverBundled() throws IOException {
        touch("custom/z88dk/bin/zcc.exe");
        File src = source("main.c");
        List<String> cmd = singleCommand(service.plan(src, project,
            config("spectrum_bin", lib("custom/z88dk/bin")), "z88dk"));
        assertEquals(lib("custom/z88dk/bin/zcc.exe"), cmd.get(0));
    }

    @Test
    void missingZ88dkReportsProfileLabel() throws IOException {
        Files.delete(base.resolve("libs/devkits/z88dk/bin/zcc.exe"));
        File src = source("main.c");
        assertEquals(new CompilePlan.Failed(BuildProblem.Z88DK_NOT_CONFIGURED, "Game Gear"),
            service.plan(src, project, config("z88dk_profile", "gg"), "z88dk"));
    }

    // ---- cc65 ----

    @Test
    void cc65AtariC() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/cc65/bin/cl65.exe"), "-t", "atari",
            "-o", outFile("main.xex"), src.getAbsolutePath()
        ), singleCommand(service.plan(src, project, config("cc65_target", "atari", "cc65_opt_level", "none"), "cc65")));
    }

    @Test
    void cc65C64AndNesWithOptions() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/cc65/bin/cl65.exe"), "-t", "c64", "-Oirs",
            "-DPAL", "-Iinclude", "--static-locals",
            "-o", outFile("main.prg"), src.getAbsolutePath()
        ), singleCommand(service.plan(src, project, config(
            "cc65_target", "c64", "cc65_opt_level", "-Oirs",
            "cc65_defines", "PAL", "cc65_includes", "include", "cc65_extra_args", "--static-locals"), "cc65")));

        List<String> nes = singleCommand(service.plan(src, project, config("cc65_target", "nes", "cc65_opt_level", "none"), "cc65"));
        assertEquals(List.of("-t", "nes"), nes.subList(1, 3));
        assertEquals(outFile("main.nes"), nes.get(nes.size() - 2));
    }

    @Test
    void cc65AtariAssemblyUsesAsmConfigAndInclude() throws IOException {
        File src = source("demo.s");
        assertEquals(List.of(
            lib("libs/devkits/cc65/bin/cl65.exe"), "-t", "none",
            "-C", lib("libs/devkits/cc65/cfg/atari-asm-xex.cfg"),
            "-I", lib("libs/devkits/cc65/asminc"),
            "-o", outFile("demo.xex"), src.getAbsolutePath()
        ), singleCommand(service.plan(src, project, config("cc65_target", "atari"), "cc65")));
    }

    @Test
    void cc65AtariAssemblyWithoutConfigFails() throws IOException {
        Files.delete(base.resolve("libs/devkits/cc65/cfg/atari-asm-xex.cfg"));
        File src = source("demo.asm");
        assertEquals(BuildProblem.CC65_ATARI_ASM_CONFIG_MISSING,
            assertInstanceOf(CompilePlan.Failed.class, service.plan(src, project, config("cc65_target", "atari"), "CC65")).problem());
    }

    @Test
    void cc65ConfiguredBinOrMissingBundled() throws IOException {
        File src = source("main.c");
        touch("tools/cc65/bin/cl65.exe");
        List<String> cmd = singleCommand(service.plan(src, project, config("cc65_bin", lib("tools/cc65/bin")), "cc65"));
        assertEquals(lib("tools/cc65/bin/cl65.exe"), cmd.get(0));

        Files.delete(base.resolve("libs/devkits/cc65/bin/cl65.exe"));
        assertEquals(BuildProblem.CC65_NOT_FOUND,
            assertInstanceOf(CompilePlan.Failed.class, service.plan(src, project, config(), "cc65")).problem());
    }

    // ---- GBDK ----

    /** Pide lcc en vez del driver de Samaruc, para caracterizar el comando de lcc. */
    private static final String[] LCC = {
        CompileCommandService.GBDK_DRIVER_KEY, CompileCommandService.GBDK_DRIVER_LCC };

    @Test
    void gbdkUsesTheSamarucDriverByDefault() throws IOException {
        File src = source("main.c");
        CompilePlan.Ready ready = ready(service.plan(src, project, config("gbdk_opt_speed", "true"), "GBDK"));
        List<List<String>> commands = ready.commands();
        assertEquals(List.of("sdcc.exe", "sdldgb.exe", "ihxcheck.exe", "makebin.exe"),
            commands.stream().map(c -> new File(c.get(0)).getName()).toList());
        assertTrue(commands.get(0).contains("--opt-code-speed"), commands.get(0).toString());
        assertEquals(outFile("main.gb"), commands.get(3).get(commands.get(3).size() - 1));
        assertEquals(List.of(new File(out, "obj")), ready.extraDirectories());
    }

    @Test
    void gbdkFallsBackToLccWhenTheDriverCannotTranslateAnOption() throws IOException {
        File src = source("main.c");
        List<String> cmd = singleCommand(service.plan(src, project, config("gbdk_extra_args", "-msm83:ap"), "GBDK"));
        assertEquals(lib("libs/devkits/gbdk/bin/lcc.exe"), cmd.get(0));
        assertTrue(cmd.contains("-msm83:ap"), cmd.toString());
    }

    @Test
    void gbdkCWithOptimizations() throws IOException {
        File src = source("main.c");
        assertEquals(List.of(
            lib("libs/devkits/gbdk/bin/lcc.exe"), "-Wf--max-allocs-per-node50000",
            "-Wf--opt-code-speed", "-Wf--opt-code-size",
            "-DGB", "-Iinc", "-Wm-yc",
            "-o", outFile("main.gb"), src.getAbsolutePath()
        ), singleCommand(service.plan(src, project, config(
            "gbdk_opt_level", "-Wf--max-allocs-per-node50000",
            "gbdk_opt_speed", "true", "gbdk_opt_size", "true",
            "gbdk_defines", "GB", "gbdk_includes", "inc", "gbdk_extra_args", "-Wm-yc", LCC[0], LCC[1]), "GBDK")));
    }

    @Test
    void gbdkAssemblySkipsOptimizationFlags() throws IOException {
        File src = source("crt.s");
        assertEquals(List.of(
            lib("libs/devkits/gbdk/bin/lcc.exe"),
            "-o", outFile("crt.gb"), src.getAbsolutePath()
        ), singleCommand(service.plan(src, project, config(
            "gbdk_opt_level", "-Wf--max-allocs-per-node50000", "gbdk_opt_speed", "true", LCC[0], LCC[1]), "GBDK")));
    }

    @Test
    void unknownCompilerFallsBackToGbdkAndMissingGbdkFails() throws IOException {
        File src = source("main.c");
        assertEquals(lib("libs/devkits/gbdk/bin/lcc.exe"),
            singleCommand(service.plan(src, project, config(LCC), "loquesea")).get(0));

        Files.delete(base.resolve("libs/devkits/gbdk/bin/lcc.exe"));
        assertEquals(new CompilePlan.Failed(BuildProblem.GBDK_NOT_FOUND, ""),
            service.plan(src, project, config(), "GBDK"));
    }

    // ---- gcc ----

    @Test
    void gccCompilesEveryStaleSourceAndLinks() throws IOException {
        File main = source("main.c");
        File util = source("util.c");
        CompilePlan.Ready ready = ready(service.plan(main, project, config("gcc_bin", ""), "gcc"));

        CompilePlan.NativeBuild nativeBuild = ready.nativeBuild().orElseThrow();
        assertEquals("gcc", nativeBuild.compiler());
        assertEquals(new File(out, "main.exe"), nativeBuild.outputFile());
        assertEquals(Set.of(main, util), Set.copyOf(nativeBuild.changedSources()));

        // Un comando por fuente y el enlace al final.
        assertEquals(3, ready.commands().size());
        List<String> link = ready.commands().get(2);
        assertEquals("gcc", link.get(0));
        assertTrue(link.contains(new File(out, "main.exe").getAbsolutePath()), link.toString());
        for (List<String> compile : ready.commands().subList(0, 2)) {
            assertTrue(compile.contains("-c"), compile.toString());
        }
    }

    @Test
    void gccUsesConfiguredBinOrFailsWhenNotOnPath() throws IOException {
        File src = source("main.c");
        touch("mingw/bin/gcc.exe");
        CompilePlan.Ready ready = ready(service.plan(src, project, config("gcc_bin", lib("mingw/bin")), "GCC"));
        assertEquals(lib("mingw/bin/gcc.exe"), ready.nativeBuild().orElseThrow().compiler());

        CompileCommandService noGcc = new CompileCommandService(new ToolchainLocator(base, true, command -> false));
        assertEquals(new CompilePlan.Failed(BuildProblem.GCC_NOT_FOUND, ""),
            noGcc.plan(src, project, config("gcc_bin", ""), "gcc"));
    }

    // ---- Utilidades ----

    @Test
    void formatsCommandsQuotingSpacesAndTabs() {
        assertEquals("zcc +zx -o \"C:/My Games/out\" \"a\tb\"",
            CompileCommandService.formatCommandForDisplay(new ArrayList<>(Arrays.asList("zcc", "+zx", "-o", "C:/My Games/out", "a\tb"))));
    }

    @Test
    void profileLabels() {
        assertEquals("Spectrum", service.z88dkProfileLabel(null));
        assertEquals("CPC", service.z88dkProfileLabel("CPC"));
        assertEquals("SMS", service.z88dkProfileLabel("sms"));
        assertEquals("Game Gear", service.z88dkProfileLabel("gg"));
        assertEquals("MSX", service.z88dkProfileLabel("msx"));
    }
}
