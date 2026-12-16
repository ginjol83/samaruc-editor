package com.retroeditor.util;

import java.net.URL;
import java.util.List;
import java.util.Optional;

import com.retroeditor.model.ConfigModel;

import javafx.scene.Scene;

/**
 * Hoja de estilo de la ventana según la apariencia: {@code app.css} (clara, "classic") o
 * {@code app-dark.css}. Las dos importan {@code theme-base.css} y solo cambian los colores
 * {@code -sam-*}.
 */
public final class AppTheme {

    public static final String LIGHT = "/css/app.css";
    public static final String DARK = "/css/app-dark.css";

    private AppTheme() {
    }

    /** Ruta de la hoja para la apariencia (las que no son classic usan la oscura). */
    public static String stylesheetPath(String appearance) {
        return ConfigModel.EDITOR_APPEARANCE_CLASSIC.equalsIgnoreCase(appearance) ? LIGHT : DARK;
    }

    /** URL externa de la hoja para la apariencia. */
    public static Optional<String> stylesheet(String appearance) {
        return resolve(stylesheetPath(appearance));
    }

    /** Quita la hoja de tema que tenga la escena y pone la de {@code appearance}. */
    public static void apply(Scene scene, String appearance) {
        if (scene == null) return;
        for (String path : List.of(LIGHT, DARK)) {
            resolve(path).ifPresent(scene.getStylesheets()::remove);
        }
        stylesheet(appearance).ifPresent(css -> {
            if (!scene.getStylesheets().contains(css)) scene.getStylesheets().add(css);
        });
    }

    /** Si la URL es una de las dos hojas de tema. */
    public static boolean isThemeStylesheet(String url) {
        return url != null && (url.endsWith(LIGHT) || url.endsWith(DARK));
    }

    private static Optional<String> resolve(String resourcePath) {
        URL resource = AppTheme.class.getResource(resourcePath);
        return Optional.ofNullable(resource).map(URL::toExternalForm);
    }
}
