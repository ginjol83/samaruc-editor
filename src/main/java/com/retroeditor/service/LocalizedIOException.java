package com.retroeditor.service;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.Objects;

/**
 * {@link IOException} cuyo mensaje sale en el idioma de la interfaz.
 * <p>
 * Los servicios no tienen acceso al bundle, pero sus errores acaban en diálogos y en la
 * consola mediante {@code getMessage()}. Esta excepción guarda la clave y los parámetros, y
 * {@link #getMessage()} los resuelve con el bundle activo ({@link AppLogger#setBundle}); sin
 * bundle, o si falta la clave, usa el texto en español. El texto pasa siempre por
 * {@link MessageFormat}: los apóstrofos se escriben {@code ''}.
 */
public class LocalizedIOException extends IOException {

    private final String key;
    private final String fallback;
    private final transient Object[] args;

    public LocalizedIOException(String key, String fallback, Object... args) {
        super(format(fallback, args));
        this.key = Objects.requireNonNull(key, "key");
        this.fallback = Objects.requireNonNull(fallback, "fallback");
        this.args = args == null ? new Object[0] : args.clone();
    }

    /** Igual, con la excepción que lo causó. */
    public LocalizedIOException(Throwable cause, String key, String fallback, Object... args) {
        this(key, fallback, args);
        initCause(cause);
    }

    public String key() {
        return key;
    }

    /** El mensaje en el idioma activo de la interfaz. */
    @Override
    public String getMessage() {
        return format(AppLogger.text(key, fallback), args);
    }

    @Override
    public String getLocalizedMessage() {
        return getMessage();
    }

    private static String format(String pattern, Object[] args) {
        try {
            return MessageFormat.format(pattern, args == null ? new Object[0] : args);
        } catch (IllegalArgumentException ex) {
            return pattern;
        }
    }
}
