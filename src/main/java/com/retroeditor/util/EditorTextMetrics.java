package com.retroeditor.util;

import java.util.Optional;

import org.fxmisc.richtext.CodeArea;

import javafx.geometry.Bounds;

/**
 * Posicion en pantalla de la columna 0 y ancho de un caracter de un editor con
 * fuente monoespaciada, medidos en una linea visible.
 *
 * <p>La caja que da {@link CodeArea#getCharacterBoundsOnScreen} para un caracter
 * lleva un margen a cada lado, asi que su ancho no sirve como ancho de caracter:
 * se usa la distancia entre las cajas del primero y el ultimo de un tramo, y el
 * borde del texto es el centro de ese margen.</p>
 *
 * @param column0X  x en pantalla del borde izquierdo de la columna 0
 * @param charWidth ancho de un caracter
 */
public record EditorTextMetrics(double column0X, double charWidth) {

    /** x en pantalla del borde izquierdo de {@code column}. */
    public double columnX(int column) {
        return column0X + column * charWidth;
    }

    /** Columna mas cercana a la x de pantalla {@code screenX} (no negativa). */
    public int columnAt(double screenX) {
        return Math.max(0, (int) Math.round((screenX - column0X) / charWidth));
    }

    /**
     * Mide en la primera linea visible que empiece por algo que no sea un
     * tabulador (los tabuladores no miden un caracter).
     */
    public static Optional<EditorTextMetrics> measure(CodeArea area) {
        if (area == null) return Optional.empty();
        int visible = area.getVisibleParagraphs().size();
        for (int v = 0; v < visible; v++) {
            int paragraph = area.visibleParToAllParIndex(v);
            String text = area.getParagraph(paragraph).getText();
            int tab = text.indexOf('\t');
            int usable = tab < 0 ? text.length() : tab;
            if (usable == 0) continue;
            int lineStart = area.getAbsolutePosition(paragraph, 0);
            Optional<Bounds> first = area.getCharacterBoundsOnScreen(lineStart, lineStart + 1);
            if (first.isEmpty() || first.get().getWidth() <= 0) continue;
            double advance = first.get().getWidth();
            if (usable > 1) {
                Optional<Bounds> last = area.getCharacterBoundsOnScreen(lineStart + usable - 1, lineStart + usable);
                // Con ajuste de linea el ultimo caracter puede estar en otra fila.
                if (last.isPresent() && Math.abs(last.get().getMinY() - first.get().getMinY()) < 1) {
                    advance = (last.get().getMinX() - first.get().getMinX()) / (usable - 1);
                }
            }
            if (advance <= 0) continue;
            double column0 = first.get().getMinX() + (first.get().getWidth() - advance) / 2;
            return Optional.of(new EditorTextMetrics(column0, advance));
        }
        return Optional.empty();
    }
}
