package com.retroeditor.service.problems;

import java.io.File;
import java.util.Objects;

/**
 * Error o aviso del compilador con su posición.
 *
 * @param severity gravedad
 * @param file     fichero al que se refiere
 * @param line     línea (desde 1)
 * @param column   columna (desde 1), o 0 si el compilador no la da
 * @param message  texto del diagnóstico, sin la ruta ni la gravedad
 */
public record Problem(Severity severity, File file, int line, int column, String message) {

    public enum Severity { ERROR, WARNING }

    public Problem {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(file, "file");
        message = message == null ? "" : message.strip();
    }

    /** {@code main.c:12:5} o {@code main.c:12}. */
    public String location() {
        return file.getName() + ":" + line + (column > 0 ? ":" + column : "");
    }
}
