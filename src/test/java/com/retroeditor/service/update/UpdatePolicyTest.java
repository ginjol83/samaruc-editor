package com.retroeditor.service.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.update.InstallationInfo.Kind;

/** Política de arranque, preferencias guardadas y detección del tipo de instalación. */
class UpdatePolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final InstallationInfo INSTALLED =
        new InstallationInfo(Kind.INSTALLED_WINDOWS, Optional.of(Path.of("C:/Program Files/Samaruc/Samaruc.exe")));

    private static UpdateCheckResult available(String version) {
        ReleaseInfo release = new ReleaseInfo(Version.parse(version).orElseThrow(), "v" + version, null, null,
            Optional.empty(), URI.create("https://github.com/x/y/releases/tag/v" + version), List.of());
        return new UpdateCheckResult.Available(new Version(1, 3, 7), release);
    }

    // ---- Cuándo se comprueba al arrancar ----

    @Test
    void checksOnFirstStartAndOnceADay() {
        UpdatePreferences never = UpdatePreferences.defaults();
        assertTrue(UpdatePolicy.shouldCheckOnStartup(INSTALLED, never, NOW));

        assertFalse(UpdatePolicy.shouldCheckOnStartup(INSTALLED, never.withLastCheck(NOW.minus(Duration.ofHours(23))), NOW));
        assertTrue(UpdatePolicy.shouldCheckOnStartup(INSTALLED, never.withLastCheck(NOW.minus(Duration.ofHours(24))), NOW));
        assertTrue(UpdatePolicy.shouldCheckOnStartup(INSTALLED, never.withLastCheck(NOW.minus(Duration.ofDays(30))), NOW));
    }

    @Test
    void aLastCheckInTheFutureDoesNotBlockChecks() {
        UpdatePreferences prefs = UpdatePreferences.defaults().withLastCheck(NOW.plus(Duration.ofDays(400)));
        assertTrue(UpdatePolicy.shouldCheckOnStartup(INSTALLED, prefs, NOW));
    }

    @Test
    void noStartupCheckWhenDisabledOrInDevelopment() {
        assertFalse(UpdatePolicy.shouldCheckOnStartup(INSTALLED, UpdatePreferences.defaults().withCheckOnStartup(false), NOW));
        InstallationInfo dev = new InstallationInfo(Kind.DEVELOPMENT, Optional.empty());
        assertFalse(UpdatePolicy.shouldCheckOnStartup(dev, UpdatePreferences.defaults(), NOW));

        InstallationInfo jar = new InstallationInfo(Kind.PORTABLE, Optional.empty());
        assertTrue(UpdatePolicy.shouldCheckOnStartup(jar, UpdatePreferences.defaults(), NOW));
    }

    // ---- Cuándo se avisa al arrancar ----

    @Test
    void skippedVersionIsNotAnnouncedButANewerOneIs() {
        UpdatePreferences skipped = UpdatePreferences.defaults().withSkippedVersion(new Version(1, 3, 8));
        assertFalse(UpdatePolicy.shouldNotifyOnStartup(available("1.3.8"), skipped));
        assertTrue(UpdatePolicy.shouldNotifyOnStartup(available("1.3.9"), skipped));
        assertTrue(UpdatePolicy.shouldNotifyOnStartup(available("1.3.8"), UpdatePreferences.defaults()));
    }

    @Test
    void nothingToAnnounceWithoutAnUpdate() {
        UpdatePreferences prefs = UpdatePreferences.defaults();
        assertFalse(UpdatePolicy.shouldNotifyOnStartup(new UpdateCheckResult.UpToDate(new Version(1, 3, 7)), prefs));
        assertFalse(UpdatePolicy.shouldNotifyOnStartup(
            new UpdateCheckResult.Failed(UpdateCheckResult.Reason.NETWORK, "offline"), prefs));
    }

    // ---- Preferencias en la configuración ----

    @Test
    void preferencesRoundTripThroughTheConfig() {
        ConfigModel config = new ConfigModel();
        assertEquals(UpdatePreferences.defaults(), UpdatePreferences.load(config));

        UpdatePreferences prefs = UpdatePreferences.defaults()
            .withCheckOnStartup(false)
            .withLastCheck(Instant.ofEpochMilli(NOW.toEpochMilli()))
            .withSkippedVersion(new Version(1, 4, 0));
        prefs.store(config);

        assertEquals("false", config.getConfigProperty(UpdatePreferences.KEY_CHECK_ON_STARTUP, ""));
        assertEquals("1.4.0", config.getConfigProperty(UpdatePreferences.KEY_SKIPPED_VERSION, ""));
        assertEquals(prefs, UpdatePreferences.load(config));

        UpdatePreferences.defaults().store(config);
        assertEquals(UpdatePreferences.defaults(), UpdatePreferences.load(config));
    }

    @Test
    void corruptPreferencesFallBackToDefaults() {
        ConfigModel config = new ConfigModel();
        config.setConfigProperty(UpdatePreferences.KEY_CHECK_ON_STARTUP, "quizas");
        config.setConfigProperty(UpdatePreferences.KEY_LAST_CHECK, "ayer");
        config.setConfigProperty(UpdatePreferences.KEY_SKIPPED_VERSION, "1.4");
        assertEquals(UpdatePreferences.defaults(), UpdatePreferences.load(config));

        config.setConfigProperty(UpdatePreferences.KEY_LAST_CHECK, "-5");
        assertEquals(Optional.empty(), UpdatePreferences.load(config).lastCheck());
    }

    // ---- Tipo de instalación ----

    @Test
    void detectsHowSamarucIsRunning() {
        String exe = "C:\\Program Files\\Samaruc\\Samaruc.exe";
        InstallationInfo installed = InstallationInfo.detect("1.3.7", exe, "Windows 11");
        assertEquals(Kind.INSTALLED_WINDOWS, installed.kind());
        assertEquals(Optional.of(Path.of(exe)), installed.launcher());
        assertTrue(installed.canInstallUpdates());

        assertEquals(Kind.PORTABLE, InstallationInfo.detect("1.3.7", null, "Windows 11").kind());
        assertEquals(Kind.PORTABLE, InstallationInfo.detect("1.3.7", " ", "Windows 11").kind());
        assertEquals(Kind.PORTABLE, InstallationInfo.detect("1.3.7", "/opt/samaruc/bin/Samaruc", "Linux").kind());
        assertFalse(InstallationInfo.detect("1.3.7", null, "Windows 11").canInstallUpdates());

        assertEquals(Kind.DEVELOPMENT, InstallationInfo.detect("dev", exe, "Windows 11").kind());
        assertEquals(Kind.DEVELOPMENT, InstallationInfo.detect(null, null, "Windows 11").kind());
    }
}
