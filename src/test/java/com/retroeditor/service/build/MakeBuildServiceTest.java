package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.model.ConfigModel;

class MakeBuildServiceTest {

    @TempDir
    Path base;

    private File project;
    private MakeBuildService service;

    @BeforeEach
    void setUp() throws IOException {
        project = Files.createDirectories(base.resolve("project")).toFile();
        service = serviceWithPath(Set.of("mingw32-make", "make"));
    }

    private MakeBuildService serviceWithPath(Set<String> commandsOnPath) {
        ToolchainLocator toolchains = new ToolchainLocator(base, true, commandsOnPath::contains);
        return new MakeBuildService(toolchains, new CompileCommandService(toolchains));
    }

    private File touch(String relative) throws IOException {
        Path file = base.resolve(relative);
        Files.createDirectories(file.getParent());
        if (!Files.exists(file)) Files.writeString(file, relative, StandardCharsets.UTF_8);
        return file.toFile();
    }

    private static ConfigModel config(String... keyValues) {
        ConfigModel config = new ConfigModel();
        config.setConfigProperty("spectrum_bin", "");
        for (int i = 0; i < keyValues.length; i += 2) {
            config.setConfigProperty(keyValues[i], keyValues[i + 1]);
        }
        return config;
    }

    // ---- Cuándo se usa make ----

    @Test
    void usesMakeWhenSelectedWhenEditingAMakefileOrWhenProjectHasOne() throws IOException {
        File main = touch("project/src/main.c");
        assertTrue(service.shouldUseMakeBuild("makefile", main, project));
        assertFalse(service.shouldUseMakeBuild("GBDK", main, project));

        File mk = touch("other/makefile.mk");
        assertTrue(service.shouldUseMakeBuild("GBDK", mk, null));

        touch("project/GNUmakefile");
        assertTrue(service.shouldUseMakeBuild("GBDK", main, project));
    }

    @Test
    void recognisesMakefileNames() throws IOException {
        for (String name : List.of("Makefile", "gnumakefile", "Makefile.mak", "makefile.MK")) {
            assertTrue(MakeBuildService.isMakefileFile(touch("names/" + name)), name);
        }
        assertFalse(MakeBuildService.isMakefileFile(touch("names/Makefile.txt")));
        assertFalse(MakeBuildService.isMakefileFile(base.resolve("names/missing").toFile()));
        assertFalse(MakeBuildService.isMakefileFile(null));
    }

    @Test
    void findsMakefileInPreferredOrder() throws IOException {
        File gnu = touch("project/GNUmakefile");
        assertEquals(Optional.of(gnu), service.findMakefile(project));

        File upper = touch("project/Makefile");
        // En Windows "Makefile" y "makefile" son el mismo fichero; "Makefile" va primero.
        assertEquals(Optional.of(upper), service.findMakefile(project));
        assertFalse(service.findMakefile(base.resolve("missing").toFile()).isPresent());
        assertFalse(service.findMakefile(null).isPresent());
    }

    @Test
    void workingDirectoryIsProjectThenSourceFolder() throws IOException {
        File src = touch("loose/main.c");
        assertEquals(project, service.workingDirectory(src, project));
        assertEquals(src.getParentFile(), service.workingDirectory(src, null));
    }

    // ---- Plan ----

    @Test
    void buildsMakeCommandWithTargetExtraArgsAndOutputVariables() throws IOException {
        File makefile = touch("project/Makefile");
        File out = new File(project, "out");
        String outPath = out.getAbsolutePath();

        MakeBuildService.MakePlan.Ready ready = assertInstanceOf(MakeBuildService.MakePlan.Ready.class,
            service.plan(null, project, config("make_extra_args", "-j4 \"CFLAGS=-O2 -g\""), "Makefile", " run "));

        assertEquals(makefile, ready.makefile());
        assertEquals(project, ready.workingDirectory());
        assertEquals(out, ready.outputDirectory());
        assertEquals(List.of(
            "mingw32-make", "-f", makefile.getAbsolutePath(), "run", "-j4", "CFLAGS=-O2 -g",
            "OUT_DIR=" + outPath, "OUTPUT_DIR=" + outPath, "BUILD_DIR=" + outPath
        ), ready.command());
        assertEquals(Map.of("OUT_DIR", outPath), ready.environment());
        assertFalse(ready.z88dkConfigMissing());
    }

    @Test
    void blankTargetIsOmittedAndConfiguredMakeIsUsed() throws IOException {
        touch("project/Makefile");
        MakeBuildService.MakePlan.Ready ready = assertInstanceOf(MakeBuildService.MakePlan.Ready.class,
            service.plan(null, project, config("make_executable", "\"C:/msys/make.exe\""), "GBDK", "  "));
        assertEquals("C:/msys/make.exe", ready.command().get(0));
        assertTrue(ready.command().get(3).startsWith("OUT_DIR="), ready.command().toString());
    }

    @Test
    void exportsZ88dkConfigAndRootWhenAvailable() throws IOException {
        touch("project/Makefile");
        touch("libs/devkits/z88dk/bin/zcc.exe");
        Files.createDirectories(base.resolve("libs/devkits/z88dk/lib/config"));

        MakeBuildService.MakePlan.Ready ready = assertInstanceOf(MakeBuildService.MakePlan.Ready.class,
            service.plan(null, project, config(), "Makefile", ""));

        assertEquals(base.resolve("libs/devkits/z88dk/lib/config").toFile().getAbsolutePath(), ready.environment().get("ZCCCFG"));
        assertEquals(base.resolve("libs/devkits/z88dk").toFile().getAbsolutePath(), ready.environment().get("Z88DK_PATH"));
        assertFalse(ready.z88dkConfigMissing());
    }

    @Test
    void flagsZ88dkWithoutConfigFolder() throws IOException {
        touch("project/Makefile");
        File z88dkBin = Files.createDirectories(base.resolve("custom/z88dk/bin")).toFile();

        MakeBuildService.MakePlan.Ready ready = assertInstanceOf(MakeBuildService.MakePlan.Ready.class,
            service.plan(null, project, config("spectrum_bin", z88dkBin.getAbsolutePath()), "Makefile", ""));

        assertTrue(ready.z88dkConfigMissing());
        assertFalse(ready.environment().containsKey("ZCCCFG"));
    }

    @Test
    void failsWithoutMakefileOrMake() throws IOException {
        assertEquals(new MakeBuildService.MakePlan.Failed(BuildProblem.MAKEFILE_NOT_FOUND, project.getAbsolutePath()),
            service.plan(null, project, config(), "Makefile", ""));

        touch("project/Makefile");
        assertEquals(new MakeBuildService.MakePlan.Failed(BuildProblem.MAKE_NOT_FOUND, ""),
            serviceWithPath(Set.of()).plan(null, project, config(), "Makefile", ""));
    }

    // ---- Recolocar artefactos ----

    @Test
    void movesOnlyArtifactExtensionsToOut() throws IOException {
        File rom = touch("project/game.GB");
        File map = touch("project/game.map");
        File source = touch("project/game.c");
        File object = touch("project/game.o");
        Files.createDirectories(base.resolve("project/sub.dsk"));
        File out = Files.createDirectories(base.resolve("project/out")).toFile();
        File stale = touch("project/out/game.GB");

        MakeBuildService.Relocation relocation = service.relocateArtifacts(project, out);

        assertEquals(new MakeBuildService.Relocation(2, List.of()), relocation);
        assertFalse(rom.exists());
        assertFalse(map.exists());
        assertTrue(source.exists() && object.exists());
        assertEquals("project/game.GB", Files.readString(stale.toPath()), "reemplaza el artefacto anterior");
        assertTrue(new File(out, "game.map").isFile());
    }

    @Test
    void relocationIgnoresMissingFolders() throws IOException {
        File out = Files.createDirectories(base.resolve("project/out")).toFile();
        assertEquals(new MakeBuildService.Relocation(0, List.of()), service.relocateArtifacts(null, out));
        assertEquals(new MakeBuildService.Relocation(0, List.of()), service.relocateArtifacts(project, base.resolve("missing").toFile()));
        assertEquals(new MakeBuildService.Relocation(0, List.of()), service.relocateArtifacts(out, out));
    }
}
