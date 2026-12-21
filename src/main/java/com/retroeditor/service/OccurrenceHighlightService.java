package com.retroeditor.service;

import java.util.Optional;

import com.retroeditor.service.MultiRangeEditService.Range;

/**
 * Que texto se resalta en el editor al mover el cursor: la palabra (letras,
 * cifras y {@code _}, con al menos una letra) en la que esta, o el texto
 * seleccionado si la seleccion cabe en una linea.
 */
public final class OccurrenceHighlightService {

    /** Seleccion mas larga que se resalta. */
    static final int MAX_SELECTION = 200;

    /** Texto a buscar; {@code wholeWord} si solo cuentan las apariciones sueltas. */
    public record Needle(String text, boolean wholeWord) {
    }

    private OccurrenceHighlightService() {
    }

    /**
     * @param lineText     texto de la linea del cursor
     * @param column       columna del cursor en esa linea
     * @param selectedText texto seleccionado ({@code null} o vacio si no hay)
     */
    public static Optional<Needle> needleAt(String lineText, int column, String selectedText) {
        if (selectedText != null && !selectedText.isEmpty()) {
            if (selectedText.length() > MAX_SELECTION || selectedText.indexOf('\n') >= 0
                    || selectedText.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new Needle(selectedText, isWord(selectedText)));
        }
        if (lineText == null || lineText.isEmpty()) return Optional.empty();
        Optional<Range> word = MultiRangeEditService.wordAt(lineText, column);
        if (word.isEmpty()) return Optional.empty();
        String text = lineText.substring(word.get().start(), word.get().end());
        if (text.chars().noneMatch(c -> Character.isLetter(c) || c == '_')) return Optional.empty();
        return Optional.of(new Needle(text, true));
    }

    private static boolean isWord(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') return false;
        }
        return true;
    }
}
