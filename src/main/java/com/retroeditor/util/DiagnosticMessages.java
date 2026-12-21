package com.retroeditor.util;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import javafx.geometry.Point2D;
import javafx.scene.control.Tooltip;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.event.MouseOverTextEvent;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

/**
 * Mensajes del compilador por linea de un editor, para mostrarlos al pasar el
 * raton sobre una linea marcada con error o aviso (en el texto y en la marca
 * del margen, ver {@link LineNumberGutter}).
 */
public final class DiagnosticMessages {

    private static final String MESSAGES_KEY = "samaruc.diagnostic.messages";
    private static final String HOVER_KEY = "samaruc.diagnostic.hover";
    private static final Duration HOVER_DELAY = Duration.ofMillis(400);
    private static final double TOOLTIP_MAX_WIDTH = 640;

    private DiagnosticMessages() {
    }

    /**
     * Sustituye los mensajes de {@code area} (linea desde 1 → texto, varios
     * mensajes de la misma linea separados por saltos de linea).
     */
    public static void set(CodeArea area, Map<Integer, String> messages) {
        if (area == null) return;
        if (messages == null || messages.isEmpty()) {
            area.getProperties().remove(MESSAGES_KEY);
            return;
        }
        area.getProperties().put(MESSAGES_KEY, Map.copyOf(messages));
        installHover(area);
    }

    /** Mensaje de la linea {@code line} (desde 1), si tiene. */
    public static Optional<String> messageFor(CodeArea area, int line) {
        if (area == null) return Optional.empty();
        Object stored = area.getProperties().get(MESSAGES_KEY);
        if (!(stored instanceof Map<?, ?> messages)) return Optional.empty();
        Object message = messages.get(line);
        return message instanceof String text && !text.isBlank() ? Optional.of(text) : Optional.empty();
    }

    /** Tooltip para la marca del margen de una linea con mensaje. */
    static Tooltip tooltip(String message) {
        Tooltip tooltip = new Tooltip(message);
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(TOOLTIP_MAX_WIDTH);
        tooltip.setShowDelay(javafx.util.Duration.millis(HOVER_DELAY.toMillis()));
        return tooltip;
    }

    private static void installHover(CodeArea area) {
        if (Boolean.TRUE.equals(area.getProperties().get(HOVER_KEY))) return;
        area.getProperties().put(HOVER_KEY, Boolean.TRUE);

        Tooltip tooltip = tooltip("");
        area.setMouseOverTextDelay(HOVER_DELAY);
        area.addEventHandler(MouseOverTextEvent.MOUSE_OVER_TEXT_BEGIN, event -> {
            int index = Math.min(event.getCharacterIndex(), area.getLength());
            int line = area.offsetToPosition(index, Bias.Forward).getMajor() + 1;
            messageFor(area, line).ifPresent(message -> {
                tooltip.setText(message);
                Point2D at = event.getScreenPosition();
                tooltip.show(area, at.getX(), at.getY() + 16);
            });
        });
        area.addEventHandler(MouseOverTextEvent.MOUSE_OVER_TEXT_END, event -> tooltip.hide());
    }
}
