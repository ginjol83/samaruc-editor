package com.retroeditor.service.update;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Cuándo se comprueba y cuándo se avisa al arrancar. La comprobación manual del menú
 * Ayuda no pasa por aquí: siempre consulta y siempre muestra el resultado.
 */
public final class UpdatePolicy {

    /** Como mucho una comprobación automática al día: la API anónima admite 60 peticiones/h por IP. */
    public static final Duration STARTUP_CHECK_INTERVAL = Duration.ofHours(24);

    private UpdatePolicy() {
    }

    /** ¿Hay que consultar GitHub al arrancar? */
    public static boolean shouldCheckOnStartup(InstallationInfo installation, UpdatePreferences preferences, Instant now) {
        Objects.requireNonNull(installation, "installation");
        Objects.requireNonNull(preferences, "preferences");
        Objects.requireNonNull(now, "now");
        if (installation.kind() == InstallationInfo.Kind.DEVELOPMENT || !preferences.checkOnStartup()) {
            return false;
        }
        return preferences.lastCheck()
            // Una fecha futura (reloj cambiado) no debe bloquear las comprobaciones para siempre.
            .map(last -> last.isAfter(now) || !now.isBefore(last.plus(STARTUP_CHECK_INTERVAL)))
            .orElse(true);
    }

    /** ¿Se anuncia al arrancar esta actualización? No, si el usuario la omitió. */
    public static boolean shouldNotifyOnStartup(UpdateCheckResult result, UpdatePreferences preferences) {
        if (!(result instanceof UpdateCheckResult.Available available)) {
            return false;
        }
        return preferences.skippedVersion()
            .map(skipped -> available.release().version().isNewerThan(skipped))
            .orElse(true);
    }
}
