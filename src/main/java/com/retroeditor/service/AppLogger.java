package com.retroeditor.service;

import java.text.MessageFormat;
import java.util.ResourceBundle;

import javafx.application.Platform;
import org.fxmisc.richtext.StyleClassedTextArea;

/**
 * Registrador centralizado pequeño que puede escribir tanto en la salida estándar como en las áreas de texto de la consola/monitor de la aplicación.
 */
public final class AppLogger {

    private static StyleClassedTextArea consoleArea;
    private static StyleClassedTextArea monitorArea;
    private static volatile ResourceBundle bundle;
    private static volatile LogFile logFile = LogFile.atDefaultLocation();

    /* Constructor privado para evitar la instanciación */
    private AppLogger() {}

    /**
     * Inicializa las áreas de texto para la consola y el monitor.
     * @param console
     * @param monitor
     */
    public static void init(StyleClassedTextArea console, StyleClassedTextArea monitor) {
        consoleArea = console;
        monitorArea = monitor;
    }

    /**
     * Establece el ResourceBundle activo para internacionalizar mensajes de log.
     */
    public static void setBundle(ResourceBundle activeBundle) {
        bundle = activeBundle;
    }

    /**
     * Registra un mensaje en la consola y en la salida estándar con una etiqueta.
     * @param tag Etiqueta para el mensaje (puede ser null).
     * @param message Mensaje a registrar.
     */
    public static void logConsole(String tag, String message) {
        String fallbackTag = i18n("log.tag.console.default", "consola");
        String line = String.format("[%s] %s", tag != null ? tag : fallbackTag, message);
        System.out.println(line);

        if (consoleArea != null) {
            Platform.runLater(() -> consoleArea.appendText(line + System.lineSeparator()));
        }
    }

    /**
     * Registra un mensaje en el monitor y en la salida estándar con una etiqueta.
     * @param tag Etiqueta para el mensaje (puede ser null).
     * @param message Mensaje a registrar.
     */
    public static void logMonitor(String tag, String message) {
        String fallbackTag = i18n("log.tag.monitor.default", "monitor");
        String line = String.format("[%s] %s", tag != null ? tag : fallbackTag, message);
        System.out.println(line);

        if (monitorArea != null) {
            Platform.runLater(() -> monitorArea.appendText(line + System.lineSeparator()));
        }
    }

    /**
     * Registra un mensaje en el monitor y en la salida estándar.
     * @param message Mensaje a registrar.
     */
    public static void logMonitor(String message) { logMonitor(i18n("log.tag.monitor.default", "monitor"), message); }

    /**
     * Registra un mensaje en la consola y en la salida estándar.
     * @param message Mensaje a registrar.
     */
    public static void logConsole(String message) { logConsole(i18n("log.tag.console.default", "consola"), message); }

    /**
     * Registra un error con su traza en la salida de error y, siempre, en el fichero de
     * registro del usuario (aunque el guardado de logs de la consola esté desactivado).
     *
     * @param tag     origen del error, normalmente el nombre de la clase
     * @param message qué se estaba haciendo; puede ser {@code null}
     * @param error   la excepción; puede ser {@code null}
     */
    public static void error(String tag, String message, Throwable error) {
        String text = "[" + (tag != null ? tag : "error") + "] "
            + (message != null && !message.isBlank() ? message : String.valueOf(error));
        System.err.println(text);
        if (error != null) {
            error.printStackTrace();
        }
        logFile.appendError(text, error);
    }

    /** Igual que {@link #error(String, String, Throwable)}, con el texto de la excepción como mensaje. */
    public static void error(String tag, Throwable error) {
        error(tag, null, error);
    }

    /** Fichero de registro en uso. */
    public static LogFile logFile() {
        return logFile;
    }

    /** Solo para tests: redirige el fichero de registro. */
    static void setLogFile(LogFile file) {
        logFile = java.util.Objects.requireNonNull(file, "file");
    }

    /**
     * Registra en el fichero las excepciones que ningún código captura, incluidas las del
     * hilo de JavaFX, sin cambiar lo que ya se hacía con ellas (mostrarlas por la salida de error).
     */
    public static void installUncaughtExceptionHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
            error("uncaught", "Excepción no capturada en el hilo " + thread.getName(), error));
    }

    /** Texto de {@code key} en el bundle activo, o {@code fallback} si no hay bundle o falta la clave. */
    public static String text(String key, String fallback) {
        try {
            ResourceBundle active = bundle;
            if (active != null && key != null && active.containsKey(key)) {
                return active.getString(key);
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    static String i18n(String key, String fallback, Object... args) {
        String pattern = fallback;

        try {
            if (bundle != null && bundle.containsKey(key)) {
                pattern = bundle.getString(key);
            }
        } catch (Exception ignored) {
        }

        if (args == null || args.length == 0) return pattern;
        try {
            return MessageFormat.format(pattern, args);
        } catch (Exception ignored) {
            return pattern;
        }
    }
}
