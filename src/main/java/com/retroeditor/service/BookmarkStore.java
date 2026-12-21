package com.retroeditor.service;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;


/**
 * Marcadores de linea guardados entre sesiones: para cada fichero (por su ruta
 * absoluta), las lineas marcadas, desde 0. Se guardan en un fichero de
 * propiedades del directorio de usuario de Samaruc.
 */
public final class BookmarkStore {

    /** Fichero por defecto: {@code ~/.samaruc-editor/bookmarks.properties}. */
    public static final Path DEFAULT_FILE =
        Path.of(System.getProperty("user.home"), ".samaruc-editor", "bookmarks.properties");

    /** Ficheros que se recuerdan como mucho; se olvidan primero los que ya no existen. */
    static final int MAX_FILES = 500;

    private final Path file;
    private final Map<String, Set<Integer>> linesByFile = new TreeMap<>();

    private BookmarkStore(Path file) {
        this.file = file;
    }

    /** Lee los marcadores guardados en {@code file}; si no existe o no se puede leer, empieza vacio. */
    public static BookmarkStore load(Path file) {
        BookmarkStore store = new BookmarkStore(file);
        if (file == null || !Files.isRegularFile(file)) return store;
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException ex) {
            AppLogger.error("BookmarkStore", "No se pudieron leer los marcadores de " + file, ex);
            return store;
        }
        for (String key : properties.stringPropertyNames()) {
            Set<Integer> lines = parseLines(properties.getProperty(key));
            if (!lines.isEmpty()) store.linesByFile.put(key, lines);
        }
        return store;
    }

    /** Lineas marcadas de {@code source} (vacio si no tiene). */
    public synchronized Set<Integer> linesFor(File source) {
        if (source == null) return Set.of();
        Set<Integer> lines = linesByFile.get(keyOf(source));
        return lines != null ? Set.copyOf(lines) : Set.of();
    }

    /** Recuerda las lineas marcadas de {@code source}; sin lineas, lo olvida. */
    public synchronized void put(File source, Collection<Integer> lines) {
        if (source == null) return;
        String key = keyOf(source);
        Set<Integer> valid = lines == null ? Set.of()
            : lines.stream().filter(line -> line != null && line >= 0).collect(Collectors.toCollection(TreeSet::new));
        if (valid.isEmpty()) {
            linesByFile.remove(key);
        } else {
            linesByFile.put(key, valid);
        }
    }

    /** Escribe los marcadores en disco. */
    public void save() {
        if (file == null) return;
        Properties properties = new Properties();
        synchronized (this) {
            forgetExcess();
            linesByFile.forEach((key, lines) -> properties.setProperty(key,
                lines.stream().map(String::valueOf).collect(Collectors.joining(","))));
        }
        try {
            Path parent = file.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                properties.store(writer, "Samaruc: marcadores de linea (Ctrl+F2), lineas desde 0");
            }
            Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            AppLogger.error("BookmarkStore", "No se pudieron guardar los marcadores en " + file, ex);
        }
    }

    private void forgetExcess() {
        if (linesByFile.size() <= MAX_FILES) return;
        List<String> missing = new ArrayList<>();
        for (String key : linesByFile.keySet()) {
            if (!new File(key).isFile()) missing.add(key);
        }
        for (String key : missing) {
            if (linesByFile.size() <= MAX_FILES) break;
            linesByFile.remove(key);
        }
        while (linesByFile.size() > MAX_FILES) {
            linesByFile.remove(linesByFile.keySet().iterator().next());
        }
    }

    private static String keyOf(File source) {
        return source.getAbsoluteFile().toPath().normalize().toString();
    }

    private static Set<Integer> parseLines(String value) {
        Set<Integer> lines = new TreeSet<>();
        if (value == null) return lines;
        for (String part : value.split(",")) {
            try {
                int line = Integer.parseInt(part.trim());
                if (line >= 0) lines.add(line);
            } catch (NumberFormatException ignored) {
                // Valor corrupto: se ignora esa linea.
            }
        }
        return lines;
    }
}
