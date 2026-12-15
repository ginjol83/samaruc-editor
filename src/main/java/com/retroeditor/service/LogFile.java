package com.retroeditor.service;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Fichero de registro de Samaruc en el perfil del usuario ({@code ~/.samaruc-editor/logs/samaruc.log}).
 * <p>
 * Vive fuera de la carpeta de instalación porque en {@code Program Files} no se puede escribir
 * sin permisos de administrador. Cuando supera {@link #DEFAULT_MAX_BYTES} se renombra a
 * {@code samaruc.log.1} (se guarda una sola copia anterior). Un fallo al escribir nunca se
 * propaga: el registro no debe romper la aplicación.
 */
public final class LogFile {

    public static final long DEFAULT_MAX_BYTES = 5L * 1024 * 1024;
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path file;
    private final long maxBytes;
    private final Clock clock;

    public LogFile(Path file, long maxBytes, Clock clock) {
        this.file = Objects.requireNonNull(file, "file");
        if (maxBytes <= 0) throw new IllegalArgumentException("maxBytes debe ser positivo");
        this.maxBytes = maxBytes;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Carpeta de registros del usuario actual. */
    public static Path defaultDirectory() {
        return Path.of(System.getProperty("user.home"), ".samaruc-editor", "logs");
    }

    public static LogFile atDefaultLocation() {
        return new LogFile(defaultDirectory().resolve("samaruc.log"), DEFAULT_MAX_BYTES, Clock.systemDefaultZone());
    }

    public Path path() {
        return file;
    }

    public Path directory() {
        Path parent = file.toAbsolutePath().getParent();
        return parent != null ? parent : file.toAbsolutePath();
    }

    /** Añade una línea con fecha y nivel, p. ej. {@code [2026-12-15 10:00:00] [INFO] texto}. */
    public void append(String level, String text) {
        appendRaw("[" + LocalDateTime.now(clock).format(TIMESTAMP) + "] [" + level + "] " + text);
    }

    /** Añade un error con su traza completa. */
    public void appendError(String text, Throwable error) {
        StringBuilder entry = new StringBuilder(text == null ? "" : text);
        if (error != null) {
            StringWriter trace = new StringWriter();
            error.printStackTrace(new PrintWriter(trace));
            entry.append(System.lineSeparator()).append(trace.toString().stripTrailing());
        }
        append("ERROR", entry.toString());
    }

    private synchronized void appendRaw(String entry) {
        try {
            Files.createDirectories(directory());
            rotateIfNeeded();
            try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                out.write(entry);
                out.write(System.lineSeparator());
            }
        } catch (IOException | RuntimeException ex) {
            System.err.println("No se puede escribir en " + file + ": " + ex.getMessage());
        }
    }

    private void rotateIfNeeded() throws IOException {
        if (Files.isRegularFile(file) && Files.size(file) >= maxBytes) {
            Files.move(file, file.resolveSibling(file.getFileName() + ".1"), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
