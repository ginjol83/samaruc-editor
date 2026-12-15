package com.retroeditor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogFileTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-15T09:30:00Z"), ZoneId.of("UTC"));

    @TempDir
    Path dir;

    @Test
    void createsTheFolderAndAppendsTimestampedLines() throws IOException {
        LogFile log = new LogFile(dir.resolve("logs").resolve("samaruc.log"), 1024 * 1024, CLOCK);

        log.append("INFO", "primera línea");
        log.append("CONSOLA", "segunda");

        List<String> lines = Files.readAllLines(log.path(), StandardCharsets.UTF_8);
        assertEquals(List.of(
            "[2026-12-15 09:30:00] [INFO] primera línea",
            "[2026-12-15 09:30:00] [CONSOLA] segunda"), lines);
        assertEquals(dir.resolve("logs").toAbsolutePath(), log.directory());
    }

    @Test
    void errorsIncludeTheStackTrace() throws IOException {
        LogFile log = new LogFile(dir.resolve("samaruc.log"), 1024 * 1024, CLOCK);

        log.appendError("[Prueba] fallo al guardar", new IllegalStateException("disco lleno"));

        String content = Files.readString(log.path(), StandardCharsets.UTF_8);
        assertTrue(content.startsWith("[2026-12-15 09:30:00] [ERROR] [Prueba] fallo al guardar"), content);
        assertTrue(content.contains("java.lang.IllegalStateException: disco lleno"), content);
        assertTrue(content.contains("at com.retroeditor.service.LogFileTest.errorsIncludeTheStackTrace"), content);
    }

    @Test
    void rotatesKeepingOnePreviousFile() throws IOException {
        Path file = dir.resolve("samaruc.log");
        LogFile log = new LogFile(file, 100, CLOCK);

        log.append("INFO", "x".repeat(120));
        log.append("INFO", "después de rotar");
        log.append("INFO", "y".repeat(120));
        log.append("INFO", "segunda rotación");

        assertEquals(List.of("[2026-12-15 09:30:00] [INFO] segunda rotación"),
            Files.readAllLines(file, StandardCharsets.UTF_8));
        List<String> previous = Files.readAllLines(dir.resolve("samaruc.log.1"), StandardCharsets.UTF_8);
        assertEquals(2, previous.size());
        assertTrue(previous.get(0).endsWith("después de rotar"));
        assertFalse(Files.exists(dir.resolve("samaruc.log.2")));
    }

    @Test
    void aFailureToWriteIsNotPropagated() throws IOException {
        Path blocker = Files.writeString(dir.resolve("no-es-carpeta"), "x");
        LogFile log = new LogFile(blocker.resolve("samaruc.log"), 1024, CLOCK);

        log.append("INFO", "no se puede escribir");
        log.appendError("tampoco", new RuntimeException());

        assertFalse(Files.exists(blocker.resolve("samaruc.log")));
    }

    @Test
    void defaultLocationIsInTheUserProfile() {
        assertEquals(Path.of(System.getProperty("user.home"), ".samaruc-editor", "logs"), LogFile.defaultDirectory());
        assertEquals(LogFile.defaultDirectory().resolve("samaruc.log"), LogFile.atDefaultLocation().path());
    }

    @Test
    void appLoggerErrorAlwaysWritesToTheLogFile() throws IOException {
        LogFile previous = AppLogger.logFile();
        LogFile log = new LogFile(dir.resolve("samaruc.log"), 1024 * 1024, CLOCK);
        try {
            AppLogger.setLogFile(log);

            AppLogger.error("Prueba", "Error en guardar", new IOException("sin permiso"));
            AppLogger.error("Prueba", new IllegalArgumentException("valor raro"));

            String content = Files.readString(log.path(), StandardCharsets.UTF_8);
            assertTrue(content.contains("[ERROR] [Prueba] Error en guardar"), content);
            assertTrue(content.contains("java.io.IOException: sin permiso"), content);
            assertTrue(content.contains("[ERROR] [Prueba] java.lang.IllegalArgumentException: valor raro"), content);
        } finally {
            AppLogger.setLogFile(previous);
        }
    }
}
