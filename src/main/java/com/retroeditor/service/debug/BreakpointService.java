package com.retroeditor.service.debug;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Breakpoints por fichero (líneas desde 1). Avisa a los oyentes de cada fichero que cambia.
 * Se usa desde el hilo de JavaFX.
 */
public final class BreakpointService {

    private final Map<File, NavigableSet<Integer>> byFile = new LinkedHashMap<>();
    private final CopyOnWriteArrayList<Consumer<File>> listeners = new CopyOnWriteArrayList<>();

    /** Pone o quita el breakpoint; devuelve si queda puesto. */
    public boolean toggle(File file, int line) {
        if (line < 1) return false;
        NavigableSet<Integer> lines = byFile.computeIfAbsent(key(file), k -> new TreeSet<>());
        boolean set = lines.add(line) || !lines.remove(line);
        if (lines.isEmpty()) byFile.remove(key(file));
        notifyChanged(file);
        return set;
    }

    public boolean has(File file, int line) {
        NavigableSet<Integer> lines = byFile.get(key(file));
        return lines != null && lines.contains(line);
    }

    /** Líneas con breakpoint de {@code file}, ordenadas. */
    public Set<Integer> lines(File file) {
        NavigableSet<Integer> lines = byFile.get(key(file));
        return lines == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(lines));
    }

    /** Todos los breakpoints, por fichero. */
    public Map<File, Set<Integer>> all() {
        Map<File, Set<Integer>> copy = new LinkedHashMap<>();
        byFile.forEach((file, lines) -> copy.put(file, Collections.unmodifiableSet(new TreeSet<>(lines))));
        return copy;
    }

    /**
     * Ajusta los breakpoints de {@code file} a una edición: desde la línea {@code fromLine}, las
     * líneas se desplazan {@code delta} (positivo al insertar, negativo al borrar). Los que caen en
     * líneas borradas se quitan.
     */
    public void shift(File file, int fromLine, int delta) {
        NavigableSet<Integer> lines = byFile.get(key(file));
        if (lines == null || delta == 0) return;
        NavigableSet<Integer> shifted = new TreeSet<>(lines.headSet(fromLine, false));
        for (int line : lines.tailSet(fromLine, true)) {
            if (delta < 0 && line < fromLine - delta) continue; // estaba en una línea borrada
            shifted.add(line + delta);
        }
        if (shifted.equals(lines)) return;
        if (shifted.isEmpty()) byFile.remove(key(file)); else byFile.put(key(file), shifted);
        notifyChanged(file);
    }

    /** Cambia los breakpoints de un fichero renombrado o movido. */
    public void rename(File from, File to) {
        NavigableSet<Integer> lines = byFile.remove(key(from));
        if (lines == null) return;
        byFile.put(key(to), lines);
        notifyChanged(from);
        notifyChanged(to);
    }

    public void clear() {
        Set<File> files = Set.copyOf(byFile.keySet());
        byFile.clear();
        files.forEach(this::notifyChanged);
    }

    /** {@code listener} recibe el fichero cuyos breakpoints cambian. */
    public void addListener(Consumer<File> listener) {
        listeners.add(listener);
    }

    private void notifyChanged(File file) {
        File changed = key(file);
        listeners.forEach(listener -> listener.accept(changed));
    }

    /** Misma clave para rutas distintas del mismo fichero. */
    public static File key(File file) {
        try {
            return file.getCanonicalFile();
        } catch (IOException e) {
            return file.getAbsoluteFile();
        }
    }
}
