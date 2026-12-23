package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.retroeditor.model.ConfigModel;

class CompilerChoiceTest {

    @Test
    void everyChoiceIsRecoveredFromWhatItSaves() {
        for (CompilerChoice choice : CompilerChoice.values()) {
            String profile = choice.isZ88dk() ? choice.z88dkPlatform().profile() : "cpc";
            String target = choice.cc65Target() != null ? choice.cc65Target() : "nes";
            assertEquals(choice, CompilerChoice.fromConfig(choice.compiler(), profile, target));
        }
    }

    @Test
    void emulatorMatchesTheOneConfigModelDerives() {
        for (CompilerChoice choice : CompilerChoice.values()) {
            ConfigModel model = new ConfigModel();
            java.util.Properties saved = new java.util.Properties();
            saved.setProperty("compilador_seleccionado", choice.compiler());
            if (choice.isZ88dk()) saved.setProperty("z88dk_profile", choice.z88dkPlatform().profile());
            if (choice.cc65Target() != null) saved.setProperty("cc65_target", choice.cc65Target());
            // El emulador se deriva con el target de cc65 que ya tuviera el modelo.
            model.applyProperties(saved);
            model.applyProperties(saved);
            assertEquals(model.getEmuladorSeleccionado(), choice.emulator(), choice.name());
        }
    }

    @Test
    void understandsOldAndMissingValues() {
        assertEquals(CompilerChoice.Z88DK_SPECTRUM, CompilerChoice.fromConfig("Spectrum", null, null));
        assertEquals(CompilerChoice.Z88DK_CPC, CompilerChoice.fromConfig("Z88DK (CPC)", "cpc", null));
        assertEquals(CompilerChoice.CC65_ATARI, CompilerChoice.fromConfig("cc65", null, null));
        assertEquals(CompilerChoice.GBDK, CompilerChoice.fromConfig(null, null, null));
        assertEquals(CompilerChoice.GBDK, CompilerChoice.fromConfig("desconocido", "msx", "nes"));
    }

    @Test
    void knowsWhichZ88dkProfilesAreValid() {
        assertTrue(Z88dkPlatform.isKnownProfile("GG"));
        assertTrue(Z88dkPlatform.isKnownProfile("msx"));
        assertFalse(Z88dkPlatform.isKnownProfile("amiga"));
        assertFalse(Z88dkPlatform.isKnownProfile(null));
        assertEquals(Z88dkPlatform.SPECTRUM, Z88dkPlatform.fromProfile("amiga"));
    }

    @Test
    void z88dkDefaultsAreTheOnesOfConfigModel() {
        ConfigModel model = new ConfigModel();
        for (Z88dkPlatform platform : Z88dkPlatform.values()) {
            Z88dkPlatformOptions withoutConfig = Z88dkPlatformOptions.load(platform, (key, fallback) -> fallback);
            Z88dkPlatformOptions fromModel = Z88dkPlatformOptions.load(platform, model::getConfigProperty);
            if (platform == Z88dkPlatform.CPC) {
                // Sin configurar, CPC hereda la clib de Spectrum; al compilar se cambia por default.
                assertEquals(ConfigModel.Z88DK_CLIB_NEW, fromModel.clib());
                assertEquals(withoutConfig.target(), fromModel.target());
                assertEquals(withoutConfig.crtOrgCode(), fromModel.crtOrgCode());
            } else {
                assertEquals(withoutConfig, fromModel, platform.name());
            }
            assertTrue(fromModel.hasValidTarget());
        }
    }

    @Test
    void z88dkOptionsSurviveSavingAndLoading() {
        Z88dkPlatformOptions options = new Z88dkPlatformOptions(
            "sdcc_iy", true, " +zx ", false, " DEBUG ", "include; libs", "-SO3");
        for (Z88dkPlatform platform : Z88dkPlatform.values()) {
            Map<String, String> saved = new HashMap<>(options.toSettings(platform));
            Z88dkPlatformOptions loaded = Z88dkPlatformOptions.load(platform, saved::getOrDefault);
            assertEquals("+zx", loaded.target());
            assertEquals("DEBUG", loaded.defines());
            assertEquals(platform.crtOrgCodeSupported(), loaded.crtOrgCode());
            assertFalse(loaded.createApp());
        }
        assertFalse(new Z88dkPlatformOptions("new", false, "zx", true, "", "", "").hasValidTarget());
        assertFalse(new Z88dkPlatformOptions("new", false, "+", true, "", "", "").hasValidTarget());
    }
}
