package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.model.ConfigModel;

class ToolchainLocatorTest {

    @TempDir
    Path base;

    private ToolchainLocator windowsLocator() {
        return new ToolchainLocator(base, true, command -> false);
    }

    private ToolchainLocator unixLocator(Set<String> commandsOnPath) {
        return new ToolchainLocator(base, false, commandsOnPath::contains);
    }

    private File touch(String relative) throws IOException {
        Path file = base.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.createFile(file);
        return file.toFile();
    }

    private File dir(String relative) throws IOException {
        return Files.createDirectories(base.resolve(relative)).toFile();
    }

    // ---- libs/devkits ----

    @Test
    void bundledBinsRequireTheExecutableForTheHostOs() throws IOException {
        touch("libs/devkits/gbdk/bin/lcc.exe");
        touch("libs/devkits/cc65/bin/cl65");
        dir("libs/devkits/z88dk/bin");

        assertEquals(Optional.of(base.resolve("libs/devkits/gbdk/bin").toFile()), windowsLocator().bundledGbdkBin());
        assertFalse(unixLocator(Set.of()).bundledGbdkBin().isPresent());

        assertEquals(Optional.of(base.resolve("libs/devkits/cc65/bin").toFile()), unixLocator(Set.of()).bundledCc65Bin());
        assertFalse(windowsLocator().bundledCc65Bin().isPresent());

        assertFalse(windowsLocator().bundledZ88dkBin().isPresent());
    }

    @Test
    void missingLibsFolderYieldsNothing() {
        ToolchainLocator locator = windowsLocator();
        assertFalse(locator.bundledGbdkBin().isPresent());
        assertFalse(locator.bundledZ88dkBin().isPresent());
        assertFalse(locator.bundledCc65Bin().isPresent());
        assertFalse(locator.bundledEmulatorJar("Emulicious").isPresent());
    }

    // ---- libs/emulators ----

    @Test
    void emulatorJarIsSearchedDirectlyAndInPrefixedSubfolders() throws IOException {
        touch("libs/emulators/emulicious/Emulicious.jar");
        touch("libs/emulators/other/Emulicious-old.jar");
        touch("libs/emulators/README.txt");

        assertEquals(Optional.of(base.resolve("libs/emulators/emulicious/Emulicious.jar").toFile()),
            windowsLocator().bundledEmulatorJar("Emulicious"));
    }

    @Test
    void emulatorJarPicksFirstByName() throws IOException {
        touch("libs/emulators/jspeccy-0.94.jar");
        touch("libs/emulators/JSpeccy-0.93.jar");

        File expected = base.resolve("libs/emulators/JSpeccy-0.93.jar").toFile();
        File other = base.resolve("libs/emulators/jspeccy-0.94.jar").toFile();
        File first = expected.compareTo(other) <= 0 ? expected : other;
        assertEquals(Optional.of(first), windowsLocator().bundledEmulatorJar("jspeccy"));
    }

    // ---- Ejecutables y rutas ----

    @Test
    void compilerExecutablePrefersExeThenBatThenBareName() throws IOException {
        File bin = dir("tools/bin");
        ToolchainLocator locator = windowsLocator();

        assertEquals(new File(bin, "zcc").getAbsolutePath(), locator.compilerExecutable(bin.getPath(), "zcc"));

        touch("tools/bin/zcc");
        assertEquals(new File(bin, "zcc").getAbsolutePath(), locator.compilerExecutable(bin.getPath(), "zcc"));

        touch("tools/bin/zcc.bat");
        assertEquals(new File(bin, "zcc.bat").getAbsolutePath(), locator.compilerExecutable(bin.getPath(), "zcc"));

        touch("tools/bin/zcc.exe");
        assertEquals(new File(bin, "zcc.exe").getAbsolutePath(), locator.compilerExecutable("\"" + bin.getPath() + "\"", "zcc"));
    }

    @Test
    void normalizesConfiguredPaths() {
        assertEquals("", ToolchainLocator.normalizeConfiguredPath(null));
        assertEquals("C:\\z88dk\\bin", ToolchainLocator.normalizeConfiguredPath("  \" C:\\z88dk\\bin \"  "));
        assertEquals("\"", ToolchainLocator.normalizeConfiguredPath("\""));
    }

    @Test
    void commandAvailabilityChecksFilesOrPath() throws IOException {
        File gcc = touch("mingw/bin/gcc.exe");
        ToolchainLocator locator = unixLocator(Set.of("make"));

        assertTrue(locator.isCommandAvailable(gcc.getAbsolutePath()));
        assertFalse(locator.isCommandAvailable(base.resolve("mingw/bin/missing.exe").toString()));
        assertTrue(locator.isCommandAvailable("make"));
        assertFalse(locator.isCommandAvailable("gcc"));
        assertFalse(locator.isCommandAvailable("  "));
    }

    @Test
    void makeExecutablePrefersConfiguredThenMingwOnWindows() {
        ToolchainLocator windows = new ToolchainLocator(base, true, Set.of("make", "mingw32-make")::contains);
        assertEquals(Optional.of("mingw32-make"), windows.makeExecutable(""));
        assertEquals(Optional.of("C:/tools/make.exe"), windows.makeExecutable(" \"C:/tools/make.exe\" "));

        assertEquals(Optional.of("make"), unixLocator(Set.of("make", "mingw32-make")).makeExecutable(null));
        assertFalse(unixLocator(Set.of()).makeExecutable("").isPresent());
    }

    @Test
    void prependToPathAddsExistingFolderOnce() throws IOException {
        File bin = dir("z88dk/bin");
        Map<String, String> env = new HashMap<>();

        ToolchainLocator.prependToPath(env, bin.getPath());
        assertEquals(bin.getPath(), env.get("PATH"));

        env.put("PATH", "other");
        ToolchainLocator.prependToPath(env, bin.getPath());
        assertEquals(bin.getPath() + File.pathSeparator + "other", env.get("PATH"));

        ToolchainLocator.prependToPath(env, bin.getPath().toUpperCase());
        ToolchainLocator.prependToPath(env, bin.getPath());
        assertEquals(bin.getPath() + File.pathSeparator + "other", env.get("PATH"),
            "no se repite (ni cambiando mayúsculas si el sistema las ignora)");

        ToolchainLocator.prependToPath(env, base.resolve("missing").toString());
        ToolchainLocator.prependToPath(env, "");
        ToolchainLocator.prependToPath(null, bin.getPath());
        assertEquals(bin.getPath() + File.pathSeparator + "other", env.get("PATH"));
    }

    // ---- z88dk ----

    private static ConfigModel config(String... keyValues) {
        ConfigModel config = new ConfigModel();
        for (int i = 0; i < keyValues.length; i += 2) {
            config.setConfigProperty(keyValues[i], keyValues[i + 1]);
        }
        return config;
    }

    @Test
    void configuredZ88dkBinUsesProfileSpecificKeyWhenSet() {
        ToolchainLocator locator = windowsLocator();
        ConfigModel cpc = config("z88dk_profile", "cpc", "cpc_bin", "C:/cpc/bin", "spectrum_bin", "C:/zx/bin");
        ConfigModel cpcWithoutOwnBin = config("z88dk_profile", "CPC", "spectrum_bin", "C:/zx/bin");
        ConfigModel gameGear = config("z88dk_profile", "gg", "gg_bin", "C:/gg/bin");

        assertEquals("C:/cpc/bin", locator.configuredZ88dkBin(cpc, "z88dk"));
        assertEquals("C:/cpc/bin", locator.configuredZ88dkBin(cpc, "Spectrum"));
        assertEquals("C:/zx/bin", locator.configuredZ88dkBin(cpcWithoutOwnBin, "z88dk"));
        assertEquals("C:/gg/bin", locator.configuredZ88dkBin(gameGear, "z88dk"));
        // Con otro compilador seleccionado (Makefile) se usa siempre spectrum_bin.
        assertEquals("C:/zx/bin", locator.configuredZ88dkBin(cpc, "Makefile"));
    }

    @Test
    void effectiveZ88dkBinPrefersConfiguredWithZccThenBundled() throws IOException {
        File configured = dir("custom/z88dk/bin");
        File bundled = dir("libs/devkits/z88dk/bin");
        ToolchainLocator locator = windowsLocator();
        ConfigModel cfg = config("spectrum_bin", "\"" + configured.getPath() + "\"");

        // Sin zcc en ninguna parte: la configurada tal cual (normalizada).
        assertEquals(configured.getPath(), locator.effectiveZ88dkBin(cfg, "z88dk"));

        touch("libs/devkits/z88dk/bin/zcc.exe");
        assertEquals(bundled.getAbsolutePath(), locator.effectiveZ88dkBin(cfg, "z88dk"));

        touch("custom/z88dk/bin/zcc");
        assertEquals(configured.getPath(), locator.effectiveZ88dkBin(cfg, "z88dk"));
    }

    @Test
    void effectiveZ88dkBinAcceptsRootFolderWithBinInside() throws IOException {
        File root = dir("z88dk");
        touch("z88dk/bin/zcc.exe");
        assertEquals(root.getPath(), windowsLocator().effectiveZ88dkBin(config("spectrum_bin", root.getPath()), "z88dk"));
    }

    @Test
    void z88dkConfigDirIsFoundFromRootBinOrNestedBin() throws IOException {
        File config = dir("z88dk/lib/config");
        dir("z88dk/bin/win32");
        ToolchainLocator locator = windowsLocator();

        assertEquals(Optional.of(config), locator.z88dkConfigDir(base.resolve("z88dk").toString()));
        assertEquals(Optional.of(config), locator.z88dkConfigDir(base.resolve("z88dk/bin").toString()));
        assertEquals(Optional.of(config), locator.z88dkConfigDir(base.resolve("z88dk/bin/win32").toString()));
        assertFalse(locator.z88dkConfigDir("").isPresent());
        assertFalse(locator.z88dkConfigDir(base.resolve("elsewhere").toString()).isPresent());
    }

    @Test
    void toolchainFileIsSearchedUpToThreeLevelsAboveTheExecutable() throws IOException {
        File source = touch("z88dk/libsrc/target/cpc/fcntl/writebyte.c");
        String relative = "libsrc/target/cpc/fcntl/writebyte.c";
        ToolchainLocator locator = windowsLocator();

        assertEquals(Optional.of(source), locator.findToolchainFile(base.resolve("z88dk/bin/zcc.exe").toString(), relative));
        assertEquals(Optional.of(source), locator.findToolchainFile(base.resolve("z88dk/bin/x/zcc.exe").toString(), relative));
        assertFalse(locator.findToolchainFile(base.resolve("z88dk/bin/x/y/zcc.exe").toString(), relative).isPresent());
        assertFalse(locator.findToolchainFile("", relative).isPresent());
    }

    // ---- cc65 ----

    @Test
    void cc65AsmFilesAreResolvedFromTheRootAboveBin() throws IOException {
        File cfg = touch("cc65/cfg/atari-asm-xex.cfg");
        File asminc = dir("cc65/asminc");
        String cl65 = base.resolve("cc65/bin/cl65.exe").toString();
        ToolchainLocator locator = windowsLocator();

        assertEquals(Optional.of(cfg), locator.cc65AtariAsmConfig(cl65));
        assertEquals(Optional.of(asminc), locator.cc65AsmIncludeDir(cl65));
        assertFalse(locator.cc65AtariAsmConfig(base.resolve("other/bin/cl65").toString()).isPresent());
        assertFalse(locator.cc65AsmIncludeDir("cl65").isPresent());
    }

    @Test
    void recognisesZ88dkCompilerNames() {
        assertTrue(ToolchainLocator.isZ88dkCompiler("z88dk"));
        assertTrue(ToolchainLocator.isZ88dkCompiler("Spectrum"));
        assertFalse(ToolchainLocator.isZ88dkCompiler("GBDK"));
        assertFalse(ToolchainLocator.isZ88dkCompiler(null));
    }
}
