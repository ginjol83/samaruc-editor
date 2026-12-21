package com.retroeditor.service;

import java.util.function.IntFunction;

/**
 * Cuantas guias de sangria lleva cada linea: una por cada nivel de 4 columnas
 * de su sangria. Una linea en blanco toma el menor nivel de las lineas con
 * texto que tiene encima y debajo, para que las guias no se corten en los
 * huecos de un bloque.
 */
public final class IndentGuideService {

    /** Columnas por nivel de sangria (las que inserta Tab). */
    public static final int INDENT_SIZE = IndentationService.TAB_SIZE;

    /** Hasta donde se busca una linea con texto alrededor de una en blanco. */
    private static final int MAX_BLANK_SCAN = 500;

    private IndentGuideService() {
    }

    /**
     * Niveles de guia de las lineas {@code from..to} (ambas incluidas) de un
     * texto de {@code lineCount} lineas que se leen con {@code line}.
     */
    public static int[] guideLevels(IntFunction<String> line, int lineCount, int from, int to) {
        int first = Math.max(0, from);
        int last = Math.min(lineCount - 1, to);
        if (last < first) return new int[0];
        int[] levels = new int[last - first + 1];
        for (int i = first; i <= last; i++) {
            String text = line.apply(i);
            int indent = indentColumns(text);
            if (indent >= 0) {
                levels[i - first] = indent / INDENT_SIZE;
                continue;
            }
            int above = nearestIndent(line, lineCount, i, -1);
            int below = nearestIndent(line, lineCount, i, 1);
            int level = Math.min(Math.max(above, 0), Math.max(below, 0)) / INDENT_SIZE;
            levels[i - first] = above < 0 || below < 0 ? 0 : level;
        }
        return levels;
    }

    /** Columnas de sangria de una linea, o -1 si esta en blanco. */
    static int indentColumns(String text) {
        if (text == null) return -1;
        int column = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') column++;
            else if (c == '\t') column += INDENT_SIZE - column % INDENT_SIZE;
            else if (c != '\r') return column;
        }
        return -1;
    }

    private static int nearestIndent(IntFunction<String> line, int lineCount, int from, int step) {
        for (int i = from + step, scanned = 0;
                i >= 0 && i < lineCount && scanned < MAX_BLANK_SCAN; i += step, scanned++) {
            int indent = indentColumns(line.apply(i));
            if (indent >= 0) return indent;
        }
        return -1;
    }
}
