package com.retroeditor.service;

import java.util.Collections;
import java.util.NavigableSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;

/**
 * Marcadores de linea de un editor (lineas desde 0). Siguen a su linea cuando
 * se insertan o borran lineas por encima.
 */
public final class LineBookmarks {

    private final NavigableSet<Integer> lines = new TreeSet<>();

    /** Pone o quita el marcador de {@code line}; devuelve si queda puesto. */
    public boolean toggle(int line) {
        if (line < 0) return false;
        if (lines.remove(line)) return false;
        lines.add(line);
        return true;
    }

    public boolean contains(int line) {
        return lines.contains(line);
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public Set<Integer> lines() {
        return Collections.unmodifiableSet(lines);
    }

    public void clear() {
        lines.clear();
    }

    /** Siguiente marcador despues de {@code line}, dando la vuelta al final. */
    public OptionalInt next(int line) {
        if (lines.isEmpty()) return OptionalInt.empty();
        Integer next = lines.higher(line);
        return OptionalInt.of(next != null ? next : lines.first());
    }

    /** Marcador anterior a {@code line}, dando la vuelta al principio. */
    public OptionalInt previous(int line) {
        if (lines.isEmpty()) return OptionalInt.empty();
        Integer previous = lines.lower(line);
        return OptionalInt.of(previous != null ? previous : lines.last());
    }

    /**
     * Ajusta los marcadores a una edicion en la linea {@code line} que quito
     * {@code removedBreaks} saltos de linea y puso {@code insertedBreaks}: los de
     * debajo se desplazan y los de lineas borradas se juntan en {@code line}.
     *
     * @return si algun marcador cambio
     */
    public boolean applyEdit(int line, int removedBreaks, int insertedBreaks) {
        if (removedBreaks == insertedBreaks || lines.isEmpty()) return false;
        NavigableSet<Integer> updated = new TreeSet<>();
        for (int b : lines) {
            if (b <= line) {
                updated.add(b);
            } else if (b <= line + removedBreaks) {
                updated.add(line);
            } else {
                updated.add(b - removedBreaks + insertedBreaks);
            }
        }
        boolean changed = !updated.equals(lines);
        lines.clear();
        lines.addAll(updated);
        return changed;
    }

    /** Numero de saltos de linea de {@code text}. */
    public static int countBreaks(String text) {
        if (text == null) return 0;
        int count = 0;
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) == '\n') count++;
        return count;
    }
}
