package com.retroeditor.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.retroeditor.service.MultiRangeEditService.Range;

/**
 * Transformaciones de texto del menu Editar: mayusculas/minusculas, ordenar
 * lineas, unir lineas, y la limpieza opcional al guardar (espacios al final de
 * las lineas y salto de linea final).
 *
 * <p>Sin JavaFX: trabaja con el texto y los desplazamientos de la seleccion.</p>
 */
public final class TextTransformService {

    /**
     * Cambio a aplicar: sustituir {@code [start, end)} por {@code replacement}
     * y dejar seleccionado {@code [selectionStart, selectionEnd)} del texto nuevo.
     */
    public record Edit(int start, int end, String replacement, int selectionStart, int selectionEnd) {
    }

    private TextTransformService() {
    }

    /**
     * Pasa a mayusculas o minusculas la seleccion o, si no hay, la palabra del
     * cursor. La seleccion queda sobre el texto cambiado.
     */
    public static Optional<Edit> changeCase(String text, int selStart, int selEnd, boolean upper) {
        if (text == null) return Optional.empty();
        Range range = selEnd > selStart
            ? new Range(selStart, selEnd)
            : MultiRangeEditService.wordAt(text, selStart).orElse(null);
        if (range == null) return Optional.empty();
        String original = text.substring(range.start(), range.end());
        String changed = upper ? original.toUpperCase(Locale.ROOT) : original.toLowerCase(Locale.ROOT);
        if (changed.equals(original)) return Optional.empty();
        return Optional.of(new Edit(range.start(), range.end(), changed,
            range.start(), range.start() + changed.length()));
    }

    /**
     * Ordena alfabeticamente (sin distinguir mayusculas) las lineas que toca la
     * seleccion; sin seleccion de varias lineas, todo el texto. Las lineas
     * enteras quedan seleccionadas.
     */
    public static Optional<Edit> sortLines(String text, int selStart, int selEnd, boolean descending) {
        if (text == null || text.isEmpty()) return Optional.empty();
        int[] block = selectedLineBlock(text, selStart, selEnd);
        if (block == null) block = new int[] {0, text.endsWith("\n") ? text.length() - 1 : text.length()};
        String original = text.substring(block[0], block[1]);
        List<String> lines = new ArrayList<>(Arrays.asList(original.split("\n", -1)));
        if (lines.size() < 2) return Optional.empty();
        Comparator<String> order = String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder());
        lines.sort(descending ? order.reversed() : order);
        String sorted = String.join("\n", lines);
        if (sorted.equals(original)) return Optional.empty();
        return Optional.of(new Edit(block[0], block[1], sorted, block[0], block[0] + sorted.length()));
    }

    /**
     * Une en una sola linea las lineas que toca la seleccion; sin seleccion de
     * varias lineas, une la linea del cursor con la siguiente. La sangria de las
     * lineas que se unen se cambia por un espacio (ninguno si la linea queda
     * vacia o la siguiente lo esta). El cursor queda en la ultima union.
     */
    public static Optional<Edit> joinLines(String text, int selStart, int selEnd) {
        if (text == null || text.isEmpty()) return Optional.empty();
        int[] block = selectedLineBlock(text, selStart, selEnd);
        if (block == null) {
            int pos = Math.max(0, Math.min(selStart, text.length()));
            int lineEnd = text.indexOf('\n', pos);
            if (lineEnd < 0) return Optional.empty();
            int lineStart = text.lastIndexOf('\n', pos - 1) + 1;
            int nextEnd = text.indexOf('\n', lineEnd + 1);
            block = new int[] {lineStart, nextEnd < 0 ? text.length() : nextEnd};
        }
        String original = text.substring(block[0], block[1]);
        String[] lines = original.split("\n", -1);
        if (lines.length < 2) return Optional.empty();
        StringBuilder joined = new StringBuilder(stripTrailing(lines[0]));
        int lastJoin = joined.length();
        for (int i = 1; i < lines.length; i++) {
            String next = lines[i].strip();
            if (joined.length() > 0 && !next.isEmpty()) joined.append(' ');
            lastJoin = joined.length();
            joined.append(next);
        }
        String result = joined.toString();
        int caret = block[0] + lastJoin;
        return Optional.of(new Edit(block[0], block[1], result, caret, caret));
    }

    /** Quita los espacios y tabuladores del final de cada linea. */
    public static String trimTrailingWhitespace(String text) {
        if (text == null || text.isEmpty()) return text;
        String[] lines = text.split("\n", -1);
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) out.append('\n');
            out.append(stripTrailing(lines[i]));
        }
        return out.toString();
    }

    /** Asegura que el texto (si no esta vacio) termina en un salto de linea. */
    public static String ensureFinalNewline(String text) {
        if (text == null || text.isEmpty() || text.endsWith("\n")) return text;
        return text + "\n";
    }

    /**
     * Desplazamiento equivalente a {@code offset} despues de quitar los espacios
     * finales de las lineas: el cursor se queda en el mismo sitio del codigo.
     */
    public static int offsetAfterTrim(String text, int offset) {
        if (text == null) return offset;
        int limit = Math.max(0, Math.min(offset, text.length()));
        int removed = 0;
        int lineStart = 0;
        while (lineStart <= text.length()) {
            int lineEnd = text.indexOf('\n', lineStart);
            if (lineEnd < 0) lineEnd = text.length();
            int contentEnd = lineEnd;
            while (contentEnd > lineStart && isBlank(text.charAt(contentEnd - 1))) contentEnd--;
            if (limit <= lineEnd) {
                removed += Math.max(0, limit - contentEnd);
                return limit - removed;
            }
            removed += lineEnd - contentEnd;
            lineStart = lineEnd + 1;
        }
        return limit - removed;
    }

    /**
     * Bloque de lineas completas {@code [inicio, fin)} (sin el ultimo salto)
     * que toca una seleccion de varias lineas, o {@code null} si la seleccion
     * esta dentro de una sola linea. Una seleccion que acaba justo al principio
     * de una linea no la incluye.
     */
    static int[] selectedLineBlock(String text, int selStart, int selEnd) {
        int start = Math.max(0, Math.min(selStart, text.length()));
        int end = Math.max(start, Math.min(selEnd, text.length()));
        if (end > start && text.charAt(end - 1) == '\n') end--;
        if (text.indexOf('\n', start) < 0 || text.indexOf('\n', start) >= end) return null;
        int blockStart = start == 0 ? 0 : text.lastIndexOf('\n', start - 1) + 1;
        int blockEnd = text.indexOf('\n', end);
        return new int[] {blockStart, blockEnd < 0 ? text.length() : blockEnd};
    }

    private static String stripTrailing(String line) {
        int end = line.length();
        while (end > 0 && isBlank(line.charAt(end - 1))) end--;
        return line.substring(0, end);
    }

    private static boolean isBlank(char c) {
        return c == ' ' || c == '\t' || c == '\r';
    }
}
