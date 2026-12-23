package com.retroeditor.service.build;

import com.retroeditor.model.ConfigModel;

/**
 * Opciones del selector de compilador: el compilador, la plataforma a la que
 * apunta y el emulador con el que se ejecuta el resultado.
 */
public enum CompilerChoice {
    GBDK(ConfigModel.COMPILER_GBDK, null, null, ConfigModel.EMULATOR_EMULICIOUS,
        "config.compiler.option.gbdk", "GBDK (Game Boy)"),
    Z88DK_SPECTRUM(ConfigModel.COMPILER_Z88DK, Z88dkPlatform.SPECTRUM, null, ConfigModel.EMULATOR_JSPECCY,
        "config.compiler.option.z88dk.spectrum", "Z88DK (Spectrum)"),
    Z88DK_CPC(ConfigModel.COMPILER_Z88DK, Z88dkPlatform.CPC, null, ConfigModel.EMULATOR_CAP32,
        "config.compiler.option.z88dk.cpc", "Z88DK (CPC)"),
    Z88DK_SMS(ConfigModel.COMPILER_Z88DK, Z88dkPlatform.SMS, null, ConfigModel.EMULATOR_EMULICIOUS,
        "config.compiler.option.z88dk.sms", "Z88DK (Master System)"),
    Z88DK_GAME_GEAR(ConfigModel.COMPILER_Z88DK, Z88dkPlatform.GAME_GEAR, null, ConfigModel.EMULATOR_EMULICIOUS,
        "config.compiler.option.z88dk.gamegear", "Z88DK (Game Gear)"),
    Z88DK_MSX(ConfigModel.COMPILER_Z88DK, Z88dkPlatform.MSX, null, ConfigModel.EMULATOR_OPENMSX,
        "config.compiler.option.z88dk.msx", "Z88DK (MSX)"),
    CC65_ATARI(ConfigModel.COMPILER_CC65, null, ConfigModel.CC65_TARGET_ATARI, ConfigModel.EMULATOR_ALTIRRA,
        "config.compiler.option.cc65", "CC65 (Atari XE/XL)"),
    CC65_C64(ConfigModel.COMPILER_CC65, null, ConfigModel.CC65_TARGET_C64, ConfigModel.EMULATOR_VICE,
        "config.compiler.option.cc65.c64", "CC65 (Commodore 64)"),
    CC65_NES(ConfigModel.COMPILER_CC65, null, ConfigModel.CC65_TARGET_NES, ConfigModel.EMULATOR_MESEN,
        "config.compiler.option.cc65.nes", "CC65 (NES)"),
    GCC(ConfigModel.COMPILER_GCC, null, null, ConfigModel.EMULATOR_EMULICIOUS,
        "config.compiler.option.gcc", "C normal (gcc)"),
    MAKEFILE(ConfigModel.COMPILER_MAKEFILE, null, null, ConfigModel.EMULATOR_EMULICIOUS, null, "Makefile");

    private final String compiler;
    private final Z88dkPlatform z88dkPlatform;
    private final String cc65Target;
    private final String emulator;
    private final String labelKey;
    private final String defaultLabel;

    CompilerChoice(String compiler, Z88dkPlatform z88dkPlatform, String cc65Target, String emulator,
                   String labelKey, String defaultLabel) {
        this.compiler = compiler;
        this.z88dkPlatform = z88dkPlatform;
        this.cc65Target = cc65Target;
        this.emulator = emulator;
        this.labelKey = labelKey;
        this.defaultLabel = defaultLabel;
    }

    /**
     * Opción que corresponde a la configuración guardada. Admite los nombres
     * antiguos del compilador ({@code Spectrum}, {@code Z88DK (CPC)}…).
     */
    public static CompilerChoice fromConfig(String compiler, String z88dkProfile, String cc65Target) {
        String normalized = ConfigModel.normalizeCompilerSelection(compiler);
        Z88dkPlatform platform = Z88dkPlatform.fromProfile(z88dkProfile);
        CompilerChoice first = null;
        for (CompilerChoice choice : values()) {
            if (!choice.compiler.equalsIgnoreCase(normalized)) continue;
            if (choice.z88dkPlatform == platform && choice.isZ88dk()) return choice;
            if (choice.cc65Target != null && choice.cc65Target.equalsIgnoreCase(cc65Target)) return choice;
            if (first == null) first = choice;
        }
        return first != null ? first : GBDK;
    }

    /** Valor de {@code compilador_seleccionado}. */
    public String compiler() { return compiler; }

    public boolean isZ88dk() { return z88dkPlatform != null; }

    /** Plataforma de z88dk, o {@code null} si el compilador es otro. */
    public Z88dkPlatform z88dkPlatform() { return z88dkPlatform; }

    /** Target de cc65, o {@code null} si el compilador es otro. */
    public String cc65Target() { return cc65Target; }

    /** Valor de {@code emulador_seleccionado}. */
    public String emulator() { return emulator; }

    /** Clave de i18n del nombre visible, o {@code null} si no se traduce. */
    public String labelKey() { return labelKey; }

    public String defaultLabel() { return defaultLabel; }
}
