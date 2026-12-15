package com.retroeditor.service.update;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.retroeditor.util.AppInfo;

/**
 * Cómo se está ejecutando Samaruc, que decide qué puede hacer "Actualizar ahora".
 *
 * @param launcher ejecutable de jpackage ({@code Samaruc.exe}) cuando la app está instalada
 */
public record InstallationInfo(Kind kind, Optional<Path> launcher) {

    public enum Kind {
        /** Instalada con el MSI/EXE de Windows: se puede descargar e instalar la nueva versión. */
        INSTALLED_WINDOWS,
        /** JAR suelto (o imagen de jpackage fuera de Windows): solo se avisa y se abre la web. */
        PORTABLE,
        /** IDE o {@code mvn javafx:run}: versión {@code dev}, sin comprobación automática. */
        DEVELOPMENT
    }

    /** Propiedad que define el lanzador nativo de jpackage con la ruta del ejecutable. */
    static final String JPACKAGE_APP_PATH = "jpackage.app-path";

    public InstallationInfo {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(launcher, "launcher");
    }

    public static InstallationInfo current() {
        return detect(AppInfo.getVersion(), System.getProperty(JPACKAGE_APP_PATH), System.getProperty("os.name", ""));
    }

    static InstallationInfo detect(String appVersion, String jpackageAppPath, String osName) {
        if (Version.parse(appVersion).isEmpty()) {
            return new InstallationInfo(Kind.DEVELOPMENT, Optional.empty());
        }
        if (jpackageAppPath == null || jpackageAppPath.isBlank()) {
            return new InstallationInfo(Kind.PORTABLE, Optional.empty());
        }
        Optional<Path> launcher = Optional.of(Path.of(jpackageAppPath));
        boolean windows = osName != null && osName.toLowerCase(Locale.ROOT).startsWith("windows");
        return new InstallationInfo(windows ? Kind.INSTALLED_WINDOWS : Kind.PORTABLE, launcher);
    }

    public boolean canInstallUpdates() {
        return kind == Kind.INSTALLED_WINDOWS;
    }
}
