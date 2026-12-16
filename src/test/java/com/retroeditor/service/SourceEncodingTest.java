package com.retroeditor.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Detecta texto UTF-8 que se volvió a guardar como si fuera Latin-1 ("CÃ³digo" en vez de
 * "Código"). Ocurrió en FXUtils y llegaba a la interfaz y a los README de proyectos nuevos.
 */
class SourceEncodingTest {

    /** "Ã" o "Â" seguidos del segundo byte de una letra acentuada leída como Latin-1. */
    private static final Pattern DOUBLE_ENCODED = Pattern.compile("[ÃÂ][\\u0080-\\u00BF]");

    @Test
    void sourcesAndResourcesHaveNoDoubleEncodedText() throws IOException {
        List<String> found = new ArrayList<>();
        for (String root : List.of("src/main/java", "src/main/resources")) {
            try (Stream<Path> files = Files.walk(Path.of(root))) {
                for (Path file : files.filter(SourceEncodingTest::isText).toList()) {
                    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                    for (int i = 0; i < lines.size(); i++) {
                        if (DOUBLE_ENCODED.matcher(lines.get(i)).find()) {
                            found.add(file + ":" + (i + 1));
                        }
                    }
                }
            }
        }
        Assertions.assertEquals(List.of(), found, "texto con la codificación rota");
    }

    private static boolean isText(Path file) {
        String name = file.getFileName().toString();
        return Files.isRegularFile(file)
            && (name.endsWith(".java") || name.endsWith(".fxml") || name.endsWith(".properties")
                || name.endsWith(".css") || name.endsWith(".html"));
    }
}
