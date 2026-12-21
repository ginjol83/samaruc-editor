package com.retroeditor.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

/**
 * Logica de las selecciones multiples del editor: buscar ocurrencias de un
 * texto, construir una seleccion en columna y calcular donde quedan los
 * cursores al escribir sobre varias selecciones a la vez.
 *
 * <p>Sin JavaFX: los rangos son desplazamientos dentro del texto.</p>
 */
public final class MultiRangeEditService {

    /** Rango {@code [start, end)} del texto. */
    public record Range(int start, int end) {
        public Range {
            if (start < 0 || end < start) {
                throw new IllegalArgumentException("Rango no valido: " + start + ".." + end);
            }
        }

        public int length() {
            return end - start;
        }

        boolean overlaps(Range other) {
            return start < other.end && other.start < end
                    || start == other.start && end == other.end;
        }
    }

    private MultiRangeEditService() {
    }

    /** Palabra (letras, cifras y {@code _}) que contiene o toca {@code caret}, si la hay. */
    public static Optional<Range> wordAt(String text, int caret) {
        if (text == null || text.isEmpty()) return Optional.empty();
        int pos = Math.max(0, Math.min(caret, text.length()));
        int start = pos;
        while (start > 0 && isWordChar(text.charAt(start - 1))) start--;
        int end = pos;
        while (end < text.length() && isWordChar(text.charAt(end))) end++;
        return end > start ? Optional.of(new Range(start, end)) : Optional.empty();
    }

    /**
     * Todas las apariciones de {@code needle} en {@code text}, sin solaparse.
     * Con {@code wholeWord} solo cuentan las que no estan pegadas a otra letra.
     */
    public static List<Range> allOccurrences(String text, String needle, boolean wholeWord) {
        List<Range> found = new ArrayList<>();
        if (text == null || needle == null || needle.isEmpty()) return found;
        int from = 0;
        while (true) {
            int index = text.indexOf(needle, from);
            if (index < 0) break;
            Range range = new Range(index, index + needle.length());
            if (!wholeWord || isWholeWord(text, range)) {
                found.add(range);
                from = range.end();
            } else {
                from = index + 1;
            }
        }
        return found;
    }

    /**
     * Siguiente aparicion de {@code needle} despues de {@code after} (dando la
     * vuelta al final del texto) que no este ya en {@code selected}.
     */
    public static Optional<Range> nextOccurrence(String text, String needle, Range after,
                                                 List<Range> selected, boolean wholeWord) {
        List<Range> all = allOccurrences(text, needle, wholeWord);
        if (all.isEmpty()) return Optional.empty();
        int from = after != null ? after.end() : 0;
        List<Range> ordered = new ArrayList<>();
        for (Range r : all) if (r.start() >= from) ordered.add(r);
        for (Range r : all) if (r.start() < from) ordered.add(r);
        for (Range candidate : ordered) {
            boolean taken = selected.stream().anyMatch(candidate::overlaps);
            if (!taken) return Optional.of(candidate);
        }
        return Optional.empty();
    }

    /**
     * Aparicion de {@code needle} anterior a {@code before} (dando la vuelta al
     * principio del texto), distinta de {@code before}.
     */
    public static Optional<Range> previousOccurrence(String text, String needle, Range before, boolean wholeWord) {
        List<Range> all = allOccurrences(text, needle, wholeWord);
        if (all.isEmpty()) return Optional.empty();
        int limit = before != null ? before.start() : text.length();
        Range candidate = null;
        for (Range r : all) {
            if (r.start() < limit) candidate = r;
        }
        if (candidate == null) candidate = all.get(all.size() - 1);
        return candidate.equals(before) ? Optional.empty() : Optional.of(candidate);
    }

    /**
     * Seleccion en columna entre las lineas {@code firstLine} y {@code lastLine}
     * (en cualquier orden) y las columnas {@code fromColumn}–{@code toColumn},
     * recortada a la longitud de cada linea. Las lineas mas cortas que la
     * columna inicial quedan con un cursor al final.
     *
     * @param lineStart  desplazamiento del inicio de cada linea
     * @param lineLength longitud de cada linea
     */
    public static List<Range> columnRanges(int firstLine, int lastLine, int fromColumn, int toColumn,
                                           IntUnaryOperator lineStart, IntUnaryOperator lineLength) {
        int top = Math.min(firstLine, lastLine);
        int bottom = Math.max(firstLine, lastLine);
        int left = Math.max(0, Math.min(fromColumn, toColumn));
        int right = Math.max(0, Math.max(fromColumn, toColumn));
        List<Range> ranges = new ArrayList<>();
        for (int line = top; line <= bottom; line++) {
            int length = lineLength.applyAsInt(line);
            int base = lineStart.applyAsInt(line);
            int start = Math.min(left, length);
            int end = Math.min(right, length);
            ranges.add(new Range(base + start, base + end));
        }
        return ranges;
    }

    /**
     * Posiciones de los cursores (una por rango, en orden de aparicion) tras
     * sustituir cada rango por su texto de {@code replacements}.
     */
    public static List<Integer> caretsAfterReplace(List<Range> ranges, List<String> replacements) {
        List<Integer> order = sortedIndexes(ranges);
        List<Integer> carets = new ArrayList<>();
        int shift = 0;
        for (int i : order) {
            Range range = ranges.get(i);
            String replacement = replacements.get(i);
            carets.add(range.start() + shift + replacement.length());
            shift += replacement.length() - range.length();
        }
        return carets;
    }

    /**
     * Posiciones de los cursores tras borrar con Retroceso ({@code forward}
     * falso) o Suprimir: un rango con texto se borra entero; uno vacio, el
     * caracter de antes o de despues.
     */
    public static List<Range> deletionRanges(List<Range> ranges, boolean forward, int textLength) {
        List<Range> result = new ArrayList<>();
        for (Range r : ranges) {
            if (r.length() > 0) {
                result.add(r);
            } else if (forward) {
                result.add(new Range(r.start(), Math.min(textLength, r.end() + 1)));
            } else {
                result.add(new Range(Math.max(0, r.start() - 1), r.end()));
            }
        }
        return result;
    }

    /** Indices de {@code ranges} ordenados por posicion. */
    public static List<Integer> sortedIndexes(List<Range> ranges) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < ranges.size(); i++) order.add(i);
        order.sort(Comparator.comparingInt((Integer i) -> ranges.get(i).start())
                .thenComparingInt(i -> ranges.get(i).end()));
        return order;
    }

    private static boolean isWholeWord(String text, Range range) {
        boolean before = range.start() > 0 && isWordChar(text.charAt(range.start() - 1));
        boolean after = range.end() < text.length() && isWordChar(text.charAt(range.end()));
        return !before && !after;
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
