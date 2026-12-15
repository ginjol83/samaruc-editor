package com.retroeditor.controller.build;

import java.io.File;

/**
 * Observa una compilación lanzada desde {@link BuildController}: recibe cada línea
 * que emite el compilador (para localizar errores y avisos) y el código de salida
 * al terminar. El código llega como número, no como texto de consola, para que el
 * resultado no dependa del idioma de la interfaz.
 *
 * <p>Ambos métodos se invocan desde el hilo de la compilación, no desde el
 * JavaFX Application Thread.
 */
public interface CompilationListener {

    /** Línea de salida del compilador o de make. */
    void onOutputLine(File buildSubject, String line);

    /** Fin de la compilación con su código de salida (0 = correcta). */
    default void onFinished(File buildSubject, int exitCode) {
    }
}
