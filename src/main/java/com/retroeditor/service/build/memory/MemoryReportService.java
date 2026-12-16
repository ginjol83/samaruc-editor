package com.retroeditor.service.build.memory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;

import com.retroeditor.service.build.CompilePlan;

/** Informe de memoria a partir del mapa que deja el enlazador. */
public final class MemoryReportService {

    private final GameBoyMapParser gameBoy = new GameBoyMapParser();

    /** El informe si el mapa existe y se entiende; vacío si no. */
    public Optional<MemoryReport> read(CompilePlan.MemoryMap memoryMap) {
        if (memoryMap == null || !memoryMap.map().isFile()) return Optional.empty();
        try {
            List<String> lines = Files.readAllLines(memoryMap.map().toPath(), StandardCharsets.ISO_8859_1);
            MemoryReport report = switch (memoryMap.format()) {
                case GAME_BOY -> gameBoy.parse(lines);
            };
            return report.regions().isEmpty() ? Optional.empty() : Optional.of(report);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }
}
