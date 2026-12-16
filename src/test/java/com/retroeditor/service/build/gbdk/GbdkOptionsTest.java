package com.retroeditor.service.build.gbdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** El reparto de opciones replica lo que hace lcc (comprobado con {@code lcc -v}). */
class GbdkOptionsTest {

    private static GbdkOptions parse(String... args) {
        return GbdkOptions.parse(List.of(args)).orElseThrow();
    }

    @Test
    void definesIncludesAndWfGoToTheCompilerInOrder() {
        GbdkOptions options = parse("-DFOO=1", "-Wf--opt-code-speed", "-Iinc");
        assertEquals(List.of("-DFOO=1", "--opt-code-speed", "-Iinc"), options.compilerOptions());
        assertTrue(options.linkerOptions().isEmpty());
    }

    @Test
    void optimizationLevelsAreDroppedBecauseLccOnlyHandsThemToTheLinker() {
        GbdkOptions options = parse("-O2");
        assertEquals(GbdkOptions.none(), options);
    }

    @Test
    void makebinOptionsWithAValueAreSplitLikeLccDoes() {
        GbdkOptions options = parse("-Wm-yo4", "-Wm-ynHOLA", "-Wm-yC", "-Wm-yS");
        assertEquals(List.of("-yo", "4", "-yn", "HOLA", "-yC", "-yS"), options.makebinOptions());
    }

    @Test
    void mbcTypeGoesToMakebinAndBankpackFromWlOrWm() {
        GbdkOptions fromWl = parse("-Wl-yt0x1B");
        assertEquals(List.of("-yt", "0x1B"), fromWl.makebinOptions());
        assertEquals(List.of("-yt0x1B"), fromWl.bankpackOptions());
        assertTrue(fromWl.linkerOptions().isEmpty());

        GbdkOptions fromWm = parse("-Wm-yt0x1B");
        assertEquals(List.of("-yt", "0x1B"), fromWm.makebinOptions());
        assertEquals(List.of("-yt0x1B"), fromWm.bankpackOptions());
    }

    @Test
    void otherWlOptionsGoToTheLinker() {
        assertEquals(List.of("-m", "-j"), parse("-Wl-m", "-Wl-j").linkerOptions());
    }

    @Test
    void autobankDebugAssemblerAndBankpackOptions() {
        GbdkOptions options = parse("-autobank", "-debug", "-Wa-l", "-Wb-v");
        assertTrue(options.autobank());
        assertTrue(options.debug());
        assertEquals(List.of("--debug"), options.compilerOptions());
        assertEquals(List.of("-l"), options.assemblerOptions());
        assertEquals(List.of("-v"), options.bankpackOptions());
    }

    @Test
    void unknownOptionsAreNotTranslatedSoLccIsUsedInstead() {
        assertFalse(GbdkOptions.parse(List.of("-msm83:ap")).isPresent());
        assertFalse(GbdkOptions.parse(List.of("-c")).isPresent());
        assertFalse(GbdkOptions.parse(List.of("-Wm-y")).isPresent());
        assertFalse(GbdkOptions.parse(List.of("-Wf")).isPresent());
    }
}
