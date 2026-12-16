package com.retroeditor.util;

import com.retroeditor.service.AppLogger;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.function.Consumer;

import javafx.application.Platform;

/**
 * Abre URLs y ficheros en el navegador del sistema. {@code Desktop.browse} puede tardar en
 * volver (arranque del navegador), así que se llama en un hilo aparte y nunca en el de JavaFX.
 */
public final class SystemBrowser {

    private SystemBrowser() {
    }

    /**
     * Abre {@code uri} en segundo plano. Si falla, se registra y se avisa a {@code onError}
     * en el hilo de JavaFX (puede ser {@code null}).
     */
    public static void open(URI uri, Consumer<Exception> onError) {
        if (uri == null) return;
        Thread opener = new Thread(() -> {
            try {
                if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    throw new IOException("Desktop.browse no soportado");
                }
                Desktop.getDesktop().browse(uri);
            } catch (Exception ex) {
                AppLogger.error("SystemBrowser", "No se pudo abrir " + uri, ex);
                if (onError != null) {
                    Platform.runLater(() -> onError.accept(ex));
                }
            }
        }, "samaruc-browser");
        opener.setDaemon(true);
        opener.start();
    }

    /** Igual que {@link #open(URI, Consumer)}, con la URL como texto; las inválidas se ignoran. */
    public static void open(String url, Consumer<Exception> onError) {
        if (url == null || url.isBlank()) return;
        try {
            open(URI.create(url.trim()), onError);
        } catch (IllegalArgumentException ex) {
            AppLogger.error("SystemBrowser", "URL no valida: " + url, ex);
            if (onError != null) onError.accept(ex);
        }
    }
}
