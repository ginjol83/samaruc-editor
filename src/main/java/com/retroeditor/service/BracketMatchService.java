package com.retroeditor.service;

import java.util.OptionalInt;

/**
 * Parejas de parentesis, corchetes y llaves: el resaltado del corchete pareja
 * y el salto de uno a otro (Ctrl+Shift+M).
 */
public final class BracketMatchService {

    private BracketMatchService() {
    }

    /**
     * Pareja del corchete que hay justo antes o justo despues de {@code caret}
     * (primero el de antes): {@code {apertura, cierre}}, o {@code null}.
     */
    public static int[] findMatchingBracket(String text, int caret) {
        int index = adjacentBracket(text, caret);
        return index < 0 ? null : pairOf(text, index);
    }

    /**
     * Posicion a la que salta el cursor: al otro corchete de la pareja que
     * toca, quedando del mismo lado (antes o despues) que estaba; si no toca
     * ninguno, al corchete de apertura del bloque que lo contiene.
     */
    public static OptionalInt jumpTarget(String text, int caret) {
        if (text == null || text.isEmpty()) return OptionalInt.empty();
        int index = adjacentBracket(text, caret);
        if (index >= 0) {
            int[] pair = pairOf(text, index);
            if (pair == null) return OptionalInt.empty();
            int other = index == pair[0] ? pair[1] : pair[0];
            boolean wasBefore = index == caret - 1;
            return OptionalInt.of(wasBefore ? other + 1 : other);
        }
        int depth = 0;
        for (int i = Math.min(caret, text.length()) - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (isCloseBracket(c)) depth++;
            else if (isOpenBracket(c)) {
                if (depth == 0) return OptionalInt.of(i);
                depth--;
            }
        }
        return OptionalInt.empty();
    }

    private static int adjacentBracket(String text, int caret) {
        if (text == null || text.isEmpty()) return -1;
        int n = text.length();
        char prev = caret > 0 && caret - 1 < n ? text.charAt(caret - 1) : '\0';
        char at = caret >= 0 && caret < n ? text.charAt(caret) : '\0';
        if (isOpenBracket(prev) || isCloseBracket(prev)) return caret - 1;
        if (isOpenBracket(at) || isCloseBracket(at)) return caret;
        return -1;
    }

    private static int[] pairOf(String text, int idx) {
        int n = text.length();
        char ch = text.charAt(idx);
        if (isOpenBracket(ch)) {
            char close = closingOf(ch);
            int depth = 1;
            for (int i = idx + 1; i < n; i++) {
                char c = text.charAt(i);
                if (c == ch) depth++;
                else if (c == close && --depth == 0) return new int[] {idx, i};
            }
            return null;
        }
        char open = openingOf(ch);
        int depth = 1;
        for (int i = idx - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (c == ch) depth++;
            else if (c == open && --depth == 0) return new int[] {i, idx};
        }
        return null;
    }

    public static boolean isOpenBracket(char c) {
        return c == '(' || c == '[' || c == '{';
    }

    public static boolean isCloseBracket(char c) {
        return c == ')' || c == ']' || c == '}';
    }

    private static char closingOf(char c) {
        return switch (c) {
            case '(' -> ')';
            case '[' -> ']';
            case '{' -> '}';
            default -> c;
        };
    }

    private static char openingOf(char c) {
        return switch (c) {
            case ')' -> '(';
            case ']' -> '[';
            case '}' -> '{';
            default -> c;
        };
    }
}
