package com.retroeditor.service;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Formato en disco de un fichero de texto abierto: codificacion y final de
 * linea con los que se leyo y con los que se volvera a guardar.
 */
public record FileFormat(Charset charset, LineEndings lineEndings) {

    /** Formato de los ficheros nuevos. */
    public static final FileFormat DEFAULT = new FileFormat(StandardCharsets.UTF_8, LineEndings.LF);

    public FileFormat {
        Objects.requireNonNull(charset, "charset");
        Objects.requireNonNull(lineEndings, "lineEndings");
    }

    /** Nombre de la codificacion para la barra de estado (UTF-8, windows-1252, ISO-8859-1). */
    public String charsetLabel() {
        return charset.name();
    }
}
