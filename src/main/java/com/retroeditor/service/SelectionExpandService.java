package com.retroeditor.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.retroeditor.service.MultiRangeEditService.Range;

/**
 * Ampliar la seleccion por bloques: palabra, contenido de una cadena, la
 * cadena con sus comillas, el contenido de unos parentesis/corchetes/llaves,
 * el bloque con ellos, la linea sin sangria, las lineas enteras... hasta todo
 * el texto. Cada paso elige el bloque mas pequeno que contiene la seleccion
 * actual y es mayor que ella.
 */
public final class SelectionExpandService {

    private SelectionExpandService() {
    }

    /** Siguiente seleccion mas amplia que {@code [start, end)}, si la hay. */
    public static Optional<Range> expand(String text, int start, int end) {
        if (text == null || text.isEmpty()) return Optional.empty();
        int s = Math.max(0, Math.min(start, end));
        int e = Math.min(text.length(), Math.max(start, end));
        Range best = null;
        for (Range candidate : candidates(text, s, e)) {
            if (candidate.start() > s || candidate.end() < e) continue;
            if (candidate.length() <= e - s) continue;
            if (best == null || candidate.length() < best.length()) best = candidate;
        }
        return Optional.ofNullable(best);
    }

    private static List<Range> candidates(String text, int s, int e) {
        List<Range> out = new ArrayList<>();
        MultiRangeEditService.wordAt(text, s).ifPresent(out::add);
        addString(text, s, e, out);
        addBrackets(text, s, e, out);
        addLines(text, s, e, out);
        out.add(new Range(0, text.length()));
        return out;
    }

    /** Cadena o caracter entre comillas en la linea de la seleccion. */
    private static void addString(String text, int s, int e, List<Range> out) {
        int lineStart = text.lastIndexOf('\n', s - 1) + 1;
        int lineEnd = text.indexOf('\n', s);
        if (lineEnd < 0) lineEnd = text.length();
        if (e > lineEnd) return;
        int i = lineStart;
        while (i < lineEnd) {
            char c = text.charAt(i);
            if (c == '"' || c == '\'') {
                int close = i + 1;
                while (close < lineEnd && text.charAt(close) != c) {
                    if (text.charAt(close) == '\\') close++;
                    close++;
                }
                if (close >= lineEnd) return;
                // expand() descarta las que no contienen la seleccion.
                out.add(new Range(i + 1, close));
                out.add(new Range(i, close + 1));
                i = close + 1;
            } else {
                i++;
            }
        }
    }

    /** Contenido y bloque de cada pareja de corchetes que contiene la seleccion. */
    private static void addBrackets(String text, int s, int e, List<Range> out) {
        int from = s;
        for (int guard = 0; guard < 200; guard++) {
            int open = enclosingOpen(text, from);
            if (open < 0) return;
            int close = matchingClose(text, open);
            if (close < 0) return;
            if (close >= e) {
                Range inner = new Range(open + 1, close);
                out.add(inner);
                out.add(trimmed(text, inner));
                out.add(new Range(open, close + 1));
            }
            from = open;
        }
    }

    private static void addLines(String text, int s, int e, List<Range> out) {
        int lineStart = text.lastIndexOf('\n', s - 1) + 1;
        int endProbe = e > s && text.charAt(e - 1) == '\n' ? e - 1 : e;
        int lineEnd = text.indexOf('\n', endProbe);
        if (lineEnd < 0) lineEnd = text.length();
        Range content = new Range(lineStart, lineEnd);
        out.add(trimmed(text, content));
        out.add(content);
        if (lineEnd < text.length()) out.add(new Range(lineStart, lineEnd + 1));
    }

    private static Range trimmed(String text, Range range) {
        int a = range.start();
        int b = range.end();
        while (a < b && Character.isWhitespace(text.charAt(a))) a++;
        while (b > a && Character.isWhitespace(text.charAt(b - 1))) b--;
        return a < b ? new Range(a, b) : range;
    }

    private static int enclosingOpen(String text, int pos) {
        int depth = 0;
        for (int i = Math.min(pos, text.length()) - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (BracketMatchService.isCloseBracket(c)) depth++;
            else if (BracketMatchService.isOpenBracket(c)) {
                if (depth == 0) return i;
                depth--;
            }
        }
        return -1;
    }

    private static int matchingClose(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (BracketMatchService.isOpenBracket(c)) depth++;
            else if (BracketMatchService.isCloseBracket(c) && --depth == 0) return i;
        }
        return -1;
    }
}
