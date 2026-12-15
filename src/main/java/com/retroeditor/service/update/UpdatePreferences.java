package com.retroeditor.service.update;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import com.retroeditor.model.ConfigModel;

/**
 * Preferencias de actualización guardadas en la configuración del usuario.
 *
 * @param checkOnStartup  buscar actualizaciones al arrancar (por defecto sí)
 * @param lastCheck       última comprobación automática o manual terminada
 * @param skippedVersion  versión que el usuario pidió no volver a anunciar al arrancar
 */
public record UpdatePreferences(boolean checkOnStartup, Optional<Instant> lastCheck, Optional<Version> skippedVersion) {

    public static final String KEY_CHECK_ON_STARTUP = "update_check_on_startup";
    public static final String KEY_LAST_CHECK = "update_last_check";
    public static final String KEY_SKIPPED_VERSION = "update_skipped_version";

    public UpdatePreferences {
        Objects.requireNonNull(lastCheck, "lastCheck");
        Objects.requireNonNull(skippedVersion, "skippedVersion");
    }

    public static UpdatePreferences defaults() {
        return new UpdatePreferences(true, Optional.empty(), Optional.empty());
    }

    /** Lee las preferencias; un valor corrupto se trata como ausente, nunca como error. */
    public static UpdatePreferences load(ConfigModel config) {
        boolean checkOnStartup = !"false".equalsIgnoreCase(config.getConfigProperty(KEY_CHECK_ON_STARTUP, "true").trim());
        Optional<Instant> lastCheck = parseEpochMillis(config.getConfigProperty(KEY_LAST_CHECK, ""));
        Optional<Version> skipped = Version.parse(config.getConfigProperty(KEY_SKIPPED_VERSION, ""));
        return new UpdatePreferences(checkOnStartup, lastCheck, skipped);
    }

    public void store(ConfigModel config) {
        config.setConfigProperty(KEY_CHECK_ON_STARTUP, Boolean.toString(checkOnStartup));
        if (lastCheck.isPresent()) {
            config.setConfigProperty(KEY_LAST_CHECK, Long.toString(lastCheck.get().toEpochMilli()));
        } else {
            config.removeConfigProperty(KEY_LAST_CHECK);
        }
        if (skippedVersion.isPresent()) {
            config.setConfigProperty(KEY_SKIPPED_VERSION, skippedVersion.get().toString());
        } else {
            config.removeConfigProperty(KEY_SKIPPED_VERSION);
        }
    }

    public UpdatePreferences withCheckOnStartup(boolean value) {
        return new UpdatePreferences(value, lastCheck, skippedVersion);
    }

    public UpdatePreferences withLastCheck(Instant value) {
        return new UpdatePreferences(checkOnStartup, Optional.of(value), skippedVersion);
    }

    public UpdatePreferences withSkippedVersion(Version value) {
        return new UpdatePreferences(checkOnStartup, lastCheck, Optional.of(value));
    }

    private static Optional<Instant> parseEpochMillis(String text) {
        try {
            long millis = Long.parseLong(text.trim());
            return millis > 0 ? Optional.of(Instant.ofEpochMilli(millis)) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }
}
