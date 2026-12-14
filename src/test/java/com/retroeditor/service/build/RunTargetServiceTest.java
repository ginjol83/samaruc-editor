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
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.retroeditor.service.build.RunTargetService.Emulator;
import com.retroeditor.service.build.RunTargetService.Found;
import com.retroeditor.service.build.RunTargetService.Missing;
import com.retroeditor.service.build.RunTargetService.Platform;
import com.retroeditor.service.build.RunTargetService.Resolution;
import com.retroeditor.service.build.RunTargetService.Unsupported;

class RunTargetServiceTest {

    @TempDir
    Path base;

    private File project;
    private File source;
    private RunTargetService service;
    private long clock = 1_700_000_000_000L;

    @BeforeEach
    void setUp() throws IOException {
        project = Files.createDirectories(base.resolve("project")).toFile();
        source = touch("project/src/game.c");
        ToolchainLocator toolchains = new ToolchainLocator(base, true, Set.<String>of()::contains);
        service = new RunTargetService(new BuildArtifactService(), new CompileCommandService(toolchains), new CpcDiskImageService());
    }

    /** Crea el fichero con una fecha de modificación creciente, para probar "el más reciente". */
    private File touch(String relative) throws IOException {
        Path file = base.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, relative, StandardCharsets.UTF_8);
        clock += 10_000;
        Files.setLastModifiedTime(file, FileTime.fromMillis(clock));
        return file.toFile();
    }

    private File out(String name) throws IOException {
        return touch("project/out/" + name);
    }

    private File found(Resolution resolution, Platform expectedPlatform) {
        Found found = assertInstanceOf(Found.class, resolution);
        assertEquals(expectedPlatform, found.target().platform());
        return found.target().artifact();
    }

    // ---- Emulador por defecto ----

    @ParameterizedTest
    @CsvSource({
        "GBDK,     spectrum, atari, EMULICIOUS",
        "makefile, spectrum, atari, EMULICIOUS",
        "z88dk,    spectrum, atari, JSPECCY",
        "Spectrum, ,         atari, JSPECCY",
        "z88dk,    CPC,      atari, CAP32",
        "z88dk,    msx,      atari, OPENMSX",
        "z88dk,    sms,      atari, EMULICIOUS",
        "z88dk,    gg,       atari, EMULICIOUS",
        "cc65,     spectrum, atari, ALTIRRA",
        "cc65,     spectrum, ,      ALTIRRA",
        "CC65,     spectrum, C64,   VICE",
        "cc65,     spectrum, nes,   MESEN",
    })
    void defaultEmulatorFollowsCompilerProfileAndTarget(String compiler, String profile, String target, Emulator expected) {
        assertEquals(expected, service.defaultEmulator(compiler, profile, target));
    }

    @Test
    void emulatorNamesMigrateCpcBoxWebAndIgnoreCase() {
        assertEquals(Optional.of(Emulator.CAP32), Emulator.fromConfigName("CPCBoxWeb"));
        assertEquals(Optional.of(Emulator.OPENMSX), Emulator.fromConfigName(" openmsx "));
        assertEquals(Optional.of(Emulator.VICE), Emulator.fromConfigName("vice"));
        assertEquals(Optional.empty(), Emulator.fromConfigName("CoffeeGB"));
        assertEquals(Optional.empty(), Emulator.fromConfigName(null));
        assertEquals(Optional.empty(), Emulator.fromConfigName("  "));
    }

    // ---- Emulador elegido → plataforma ----

    @ParameterizedTest
    @CsvSource({
        "Emulicious, GBDK,  sms,      atari, GAMEBOY",
        "Emulicious, z88dk, spectrum, atari, GAMEBOY",
        "Emulicious, z88dk, sms,      atari, SMS",
        "Emulicious, z88dk, gg,       atari, SMS",
        "JSpeccy,    z88dk, cpc,      atari, SPECTRUM",
        "Cap32,      GBDK,  spectrum, atari, CPC",
        "CPCBoxWeb,  z88dk, cpc,      atari, CPC",
        "openMSX,    z88dk, msx,      atari, MSX",
        "Mesen,      cc65,  ,         atari, NES",
        "VICE,       GBDK,  ,         atari, C64",
        "Altirra,    cc65,  ,         c64,   C64",
        "VICE,       cc65,  ,         atari, C64",
        "Otro,       cc65,  ,         c64,   C64",
        "Otro,       cc65,  ,         atari, ATARI",
        "Otro,       cc65,  ,         nes,   NES",
        ",           cc65,  ,         nes,   NES",
    })
    void selectedEmulatorDecidesThePlatform(String emulator, String compiler, String profile, String target, Platform expected) {
        assertEquals(Optional.of(expected), service.platformForSource(emulator, compiler, profile, target));
    }

    @Test
    void unknownEmulatorWithoutCc65IsUnsupported() {
        assertEquals(Optional.empty(), service.platformForSource("Otro", "GBDK", "spectrum", "c64"));
        Resolution resolution = service.resolveForSource("Otro", "GBDK", "spectrum", "atari", source, project);
        assertEquals("Otro", assertInstanceOf(Unsupported.class, resolution).emulatorName());
        assertInstanceOf(Unsupported.class, service.resolveForSource(null, "z88dk", "cpc", "atari", source, project));
    }

    // ---- Artefacto tras compilar ----

    @Test
    void gameBoyOnlyUsesTheRomNamedAfterTheSource() throws IOException {
        out("other.gb");
        Missing missing = assertInstanceOf(Missing.class,
            service.resolveForSource("Emulicious", "GBDK", null, null, source, project));
        assertEquals(new File(project, "out/game.gb"), missing.expected());

        File rom = out("game.gb");
        assertEquals(rom, found(service.resolveForSource("Emulicious", "GBDK", null, null, source, project), Platform.GAMEBOY));
    }

    @Test
    void spectrumPrefersTapAndHasNoFallback() throws IOException {
        out("other.tap");
        assertInstanceOf(Missing.class, service.resolveForSource("JSpeccy", "z88dk", "spectrum", null, source, project));

        File z80 = out("game.z80");
        assertEquals(z80, found(service.resolveForSource("JSpeccy", "z88dk", "spectrum", null, source, project), Platform.SPECTRUM));
        File tap = out("game.tap");
        assertEquals(tap, found(service.resolveForSource("JSpeccy", "z88dk", "spectrum", null, source, project), Platform.SPECTRUM));
    }

    @Test
    void gameGearPrefersGgEvenWithANewerSmsLeftBehind() throws IOException {
        File gg = out("game.gg");
        out("game.sms");
        assertEquals(gg, found(service.resolveForSource("Emulicious", "z88dk", "gg", null, source, project), Platform.SMS));

        File sms = new File(project, "out/game.sms");
        assertEquals(sms, found(service.resolveForSource("Emulicious", "z88dk", "sms", null, source, project), Platform.SMS));
    }

    @Test
    void smsFallbackKeepsTheExtensionPreference() throws IOException {
        File olderSms = out("other.sms");
        out("newer.gg");
        assertEquals(olderSms, found(service.resolveForSource("Emulicious", "z88dk", "sms", null, source, project), Platform.SMS));
    }

    @Test
    void msxPrefersRomThenFallsBackToNewestMsxMedium() throws IOException {
        out("disk.dsk");
        File newest = out("cart.bin");
        assertEquals(newest, found(service.resolveForSource("openMSX", "z88dk", "msx", null, source, project), Platform.MSX));

        File rom = out("game.rom");
        assertEquals(rom, found(service.resolveForSource("openMSX", "z88dk", "msx", null, source, project), Platform.MSX));
    }

    @Test
    void cpcUsesTheZ88dkOutputNameAndPrefersTheCartridge() throws IOException {
        // z88dk recibe el nombre normalizado y recortado: my-game.c -> MYGA.
        File cpcSource = touch("project/src/my-game.c");
        File cpr = out("MYGA.cpr");
        out("MYGA.dsk");
        out("newer.cdt");
        Resolution resolution = service.resolveForSource("Cap32", "z88dk", "cpc", null, cpcSource, project);
        assertEquals(cpr, found(resolution, Platform.CPC));
    }

    @Test
    void spectrumSnapshotKeepsTheSourceNameInsteadOfTheCpcName() throws IOException {
        File zxSource = touch("project/src/mi_juego.c");
        File sna = out("mi_juego.sna");
        assertEquals(sna, found(service.resolveForSource("JSpeccy", "z88dk", "spectrum", null, zxSource, project), Platform.SPECTRUM));
    }

    @Test
    void msxDiskKeepsTheSourceNameAndBeatsANewerFallback() throws IOException {
        File msxSource = touch("project/src/mi_juego.c");
        File dsk = out("mi_juego.dsk");
        out("otro.bin");
        assertEquals(dsk, found(service.resolveForSource("openMSX", "z88dk", "msx", null, msxSource, project), Platform.MSX));
    }

    @Test
    void cpcContainerHintUsesTheZ88dkOutputName() throws IOException {
        File cpcSource = touch("project/src/my-game.c");
        out("MYGA.cpc");
        Missing missing = assertInstanceOf(Missing.class, service.resolveForSource("Cap32", "z88dk", "cpc", null, cpcSource, project));
        assertEquals(new File(project, "out/MYGA.cpc"), missing.expected());
        assertTrue(missing.expected().exists());
    }

    @Test
    void cpcFallsBackToNewestMediumAndReportsTheCpcContainer() throws IOException {
        File wav = out("tape.wav");
        assertEquals(wav, found(service.resolveForSource("Cap32", "z88dk", "cpc", null, source, project), Platform.CPC));

        Files.delete(wav.toPath());
        out("GAME.cpc");
        Missing missing = assertInstanceOf(Missing.class, service.resolveForSource("Cap32", "z88dk", "cpc", null, source, project));
        assertEquals(new File(project, "out/GAME.cpc"), missing.expected());
        assertTrue(missing.expected().exists());
    }

    @Test
    void cc65TargetsResolveTheirOwnArtifacts() throws IOException {
        File atr = out("game.atr");
        File xex = out("game.xex");
        assertEquals(xex, found(service.resolveForSource("Altirra", "cc65", null, "atari", source, project), Platform.ATARI));

        File d64 = out("disk.d64");
        assertEquals(d64, found(service.resolveForSource("VICE", "cc65", null, "c64", source, project), Platform.C64));

        assertInstanceOf(Missing.class, service.resolveForSource("Mesen", "cc65", null, "nes", source, project));
        File nes = out("cart.nes");
        assertEquals(nes, found(service.resolveForSource("Mesen", "cc65", null, "nes", source, project), Platform.NES));
        assertTrue(atr.exists());
    }

    @Test
    void withoutProjectTheOutputFolderSitsNextToTheSource() throws IOException {
        File loose = touch("loose/demo.c");
        File rom = touch("loose/out/demo.gb");
        assertEquals(rom, found(service.resolveForSource("Emulicious", "GBDK", null, null, loose, null), Platform.GAMEBOY));
    }

    // ---- Abrir una ROM existente ----

    @ParameterizedTest
    @CsvSource({
        "game.GB,   GAMEBOY",
        "game.gbc,  GAMEBOY",
        "game.tap,  SPECTRUM",
        "game.sna,  SPECTRUM",
        "game.gg,   SMS",
        "game.dsk,  MSX",
        "game.ds2,  MSX",
        "game.nes,  NES",
        "game.cpr,  CPC",
        "game.edsk, CPC",
        "game.xex,  ATARI",
        "game.prg,  C64",
        "game.crt,  C64",
    })
    void romExtensionPicksTheFirstMatchingPlatform(String name, Platform expected) {
        assertEquals(Optional.of(expected), service.platformForRom(new File(name)));
    }

    @Test
    void unsupportedRomsAreRejected() throws IOException {
        assertEquals(Optional.empty(), service.platformForRom(new File("notes.txt")));
        assertEquals(Optional.empty(), service.platformForRom(new File("noext")));
        assertEquals(Optional.empty(), service.platformForRom(null));

        assertTrue(service.isSupportedRom(out("game.nes")));
        assertFalse(service.isSupportedRom(new File(project, "out/missing.nes")));
        assertFalse(service.isSupportedRom(out("readme.txt")));
        assertFalse(service.isSupportedRom(project));
    }

    @Test
    void cap32OnlyLoadsItsOwnMediaFormats() {
        for (String name : List.of("a.dsk", "a.CDT", "a.voc", "a.cpr", "a.sna", "a.zip")) {
            assertTrue(service.isCap32Medium(new File(name)), name);
        }
        for (String name : List.of("a.edsk", "a.wav", "a.cpc")) {
            assertFalse(service.isCap32Medium(new File(name)), name);
        }
    }

    // ---- Artefactos para releases ----

    @Test
    void buildArtifactsListsReleaseFormatsNewestFirst() throws IOException {
        File gb = out("game.gb");
        out("game.sms");
        out("game.nes");
        out("game.map");
        File rom = out("game.rom");
        File prg = out("game.prg");
        Files.createDirectories(project.toPath().resolve("out/sub.gb"));

        assertEquals(List.of(prg, rom, gb), service.buildArtifacts(project));
    }

    @Test
    void buildArtifactsIsEmptyWithoutOutputFolder() {
        assertEquals(List.of(), service.buildArtifacts(project));
    }

    @Test
    void extensionOfIsLowerCaseWithoutDot() {
        assertEquals("gb", RunTargetService.extensionOf(new File("A.GB")));
        assertEquals("", RunTargetService.extensionOf(new File("trailing.")));
        assertEquals("", RunTargetService.extensionOf(null));
    }
}
