package com.retroeditor.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Localiza el ejecutable {@code java} con el que lanzar procesos Java hijos (JSpeccy, Emulicious).
 *
 * <p>En la versión instalada, la aplicación corre sobre el runtime que empaqueta jpackage y el
 * usuario puede no tener Java en el PATH; por eso se usa primero el {@code bin/java(.exe)} del
 * runtime actual ({@code java.home}) y solo se recurre a {@code java} del PATH si no existe.</p>
 */
public final class JavaExecutableLocator {

    static final String PATH_FALLBACK = "java";

    private JavaExecutableLocator() {
    }

    /** Ruta del ejecutable java del runtime en curso o {@code "java"} si no se encuentra. */
    public static String locate() {
        String os = System.getProperty("os.name", "");
        return locate(System.getProperty("java.home"), os.toLowerCase(Locale.ROOT).contains("win"));
    }

    static String locate(String javaHome, boolean windows) {
        if (javaHome == null || javaHome.isBlank()) {
            return PATH_FALLBACK;
        }
        Path executable = Path.of(javaHome, "bin", windows ? "java.exe" : "java");
        return Files.isRegularFile(executable) ? executable.toString() : PATH_FALLBACK;
    }
}
