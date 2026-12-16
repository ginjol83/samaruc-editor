package com.retroeditor.service.build;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Proyectos de varios ficheros sin Makefile. Un {@code samaruc.json} en la raíz del proyecto dice
 * qué fuentes forman el programa:
 *
 * <pre>
 * {
 *   "name": "mijuego",
 *   "sources": ["src"]
 * }
 * </pre>
 *
 * <ul>
 *   <li>{@code name}: nombre de la ROM/programa (por defecto, el de la carpeta del proyecto).</li>
 *   <li>{@code sources}: ficheros o carpetas, relativos a la raíz; de las carpetas se toman, con sus
 *       subcarpetas, los {@code .c}, {@code .s} y {@code .asm} (por defecto, {@code ["src"]}).</li>
 * </ul>
 *
 * Solo se compila como proyecto si el fichero abierto es una de esas fuentes; si no, se compila
 * ese fichero solo, como siempre.
 */
public final class ProjectBuildService {

    public static final String PROJECT_FILE = "samaruc.json";
    private static final Set<String> SOURCE_EXTENSIONS = Set.of("c", "s", "asm");
    private static final Set<String> HEADER_EXTENSIONS = Set.of("h", "inc");
    private static final Set<String> SKIPPED_DIRECTORIES = Set.of("out", "obj", "build");

    private final ObjectMapper mapper = new ObjectMapper();

    /** Un programa de varios fuentes. */
    public record ProjectBuild(File root, String name, List<File> sources) {
        public ProjectBuild {
            sources = List.copyOf(sources);
        }

        /** Instante de modificación más reciente de las cabeceras del proyecto (0 si no hay). */
        public long newestHeaderModified() {
            try (Stream<Path> files = walk(root.toPath())) {
                return files.filter(p -> HEADER_EXTENSIONS.contains(extension(p)))
                    .mapToLong(p -> p.toFile().lastModified())
                    .max().orElse(0L);
            } catch (IOException e) {
                return Long.MAX_VALUE;
            }
        }
    }

    /** El proyecto de {@code projectRoot}, si tiene {@value #PROJECT_FILE} y alguna fuente. */
    public Optional<ProjectBuild> load(File projectRoot) throws IOException {
        if (projectRoot == null) return Optional.empty();
        File projectFile = new File(projectRoot, PROJECT_FILE);
        if (!projectFile.isFile()) return Optional.empty();

        JsonNode json = mapper.readTree(projectFile);
        String name = json.path("name").asText("").trim();
        if (name.isEmpty()) name = projectRoot.getName();

        List<String> entries = new ArrayList<>();
        JsonNode sources = json.path("sources");
        if (sources.isArray()) {
            sources.forEach(node -> entries.add(node.asText("")));
        } else if (sources.isTextual()) {
            entries.add(sources.asText());
        } else {
            entries.add("src");
        }

        Path root = projectRoot.toPath().toAbsolutePath().normalize();
        Set<File> files = new LinkedHashSet<>();
        for (String entry : entries) {
            if (entry == null || entry.isBlank()) continue;
            Path path = root.resolve(entry.trim()).normalize();
            if (!path.startsWith(root)) {
                throw new IOException(PROJECT_FILE + ": la fuente " + entry + " está fuera del proyecto");
            }
            if (Files.isDirectory(path)) {
                try (Stream<Path> found = walk(path)) {
                    found.filter(p -> SOURCE_EXTENSIONS.contains(extension(p)))
                        .sorted(Comparator.comparing(Path::toString))
                        .forEach(p -> files.add(p.toFile()));
                }
            } else if (Files.isRegularFile(path)) {
                files.add(path.toFile());
            }
        }
        if (files.isEmpty()) return Optional.empty();
        return Optional.of(new ProjectBuild(root.toFile(), name, new ArrayList<>(files)));
    }

    /** El proyecto si {@code source} es una de sus fuentes; si no (o si el fichero no es válido), vacío. */
    public Optional<ProjectBuild> forSource(File source, File projectRoot) {
        if (source == null) return Optional.empty();
        try {
            Optional<ProjectBuild> build = load(projectRoot);
            Path wanted = source.toPath().toAbsolutePath().normalize();
            return build.filter(b -> b.sources().stream()
                .anyMatch(s -> s.toPath().toAbsolutePath().normalize().equals(wanted)));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Contenido de {@value #PROJECT_FILE} para un proyecto nuevo. */
    public static String defaultProjectFile(String name) {
        String safe = name == null ? "" : name.replace("\\", "\\\\").replace("\"", "\\\"");
        return "{\n  \"name\": \"" + safe + "\",\n  \"sources\": [\"src\"]\n}\n";
    }

    /** Ficheros regulares bajo {@code dir}, sin entrar en {@code out/}, {@code obj/}, {@code build/} ni carpetas ocultas. */
    private static Stream<Path> walk(Path dir) throws IOException {
        return Files.walk(dir)
            .filter(p -> {
                Path relative = dir.relativize(p);
                for (Path part : relative) {
                    String name = part.toString();
                    if (name.startsWith(".") || SKIPPED_DIRECTORIES.contains(name.toLowerCase(Locale.ROOT))) {
                        return false;
                    }
                }
                return true;
            })
            .filter(Files::isRegularFile);
    }

    private static String extension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
