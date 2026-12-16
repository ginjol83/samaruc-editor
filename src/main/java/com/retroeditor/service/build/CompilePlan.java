package com.retroeditor.service.build;

import java.io.File;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Resultado de preparar una compilación: los comandos a ejecutar o el motivo por el que no se puede. */
public sealed interface CompilePlan {

    /**
     * Compilación lista.
     *
     * @param commands         comandos a ejecutar en orden; se para en el primero que falle
     * @param workingDirectory carpeta desde la que se lanzan (la del fuente)
     * @param outputDirectory  carpeta {@code out/} donde se deja el resultado
     * @param nativeBuild      detalle de la compilación nativa con gcc, si lo es
     * @param extraDirectories carpetas que deben existir antes de ejecutar (además de {@code outputDirectory})
     * @param memoryMap        mapa del enlazador del que sacar el informe de memoria, si lo genera
     */
    record Ready(List<List<String>> commands,
                 File workingDirectory,
                 File outputDirectory,
                 Optional<NativeBuild> nativeBuild,
                 List<File> extraDirectories,
                 Optional<MemoryMap> memoryMap) implements CompilePlan {
        public Ready {
            commands = commands.stream().map(List::copyOf).toList();
            Objects.requireNonNull(outputDirectory, "outputDirectory");
            nativeBuild = nativeBuild != null ? nativeBuild : Optional.empty();
            extraDirectories = extraDirectories != null ? List.copyOf(extraDirectories) : List.of();
            memoryMap = memoryMap != null ? memoryMap : Optional.empty();
        }

        public Ready(List<List<String>> commands, File workingDirectory, File outputDirectory,
                     Optional<NativeBuild> nativeBuild, List<File> extraDirectories) {
            this(commands, workingDirectory, outputDirectory, nativeBuild, extraDirectories, Optional.empty());
        }

        public Ready(List<List<String>> commands, File workingDirectory, File outputDirectory,
                     Optional<NativeBuild> nativeBuild) {
            this(commands, workingDirectory, outputDirectory, nativeBuild, List.of());
        }
    }

    /**
     * Compilación nativa incremental con gcc.
     *
     * @param compiler       ejecutable de gcc usado
     * @param outputFile     ejecutable que se genera
     * @param changedSources fuentes que se recompilan (vacío si todos los {@code .o} están al día)
     */
    record NativeBuild(String compiler, File outputFile, List<File> changedSources) {
        public NativeBuild {
            changedSources = List.copyOf(changedSources);
        }
    }

    /** Formatos de mapa del enlazador que Samaruc sabe leer. */
    enum MapFormat {
        /** {@code sdldgb -m} de GBDK (Game Boy). */
        GAME_BOY
    }

    /**
     * Mapa que deja el enlazador y programa al que corresponde.
     *
     * @param format formato del mapa
     * @param map    fichero {@code .map}
     * @param image  ROM o programa generado
     */
    record MemoryMap(MapFormat format, File map, File image) {
        public MemoryMap {
            Objects.requireNonNull(format, "format");
            Objects.requireNonNull(map, "map");
            Objects.requireNonNull(image, "image");
        }
    }

    /** No se puede compilar; {@code detail} completa el motivo (por ejemplo, el perfil de z88dk). */
    record Failed(BuildProblem problem, String detail) implements CompilePlan {
        public Failed {
            Objects.requireNonNull(problem, "problem");
            detail = detail != null ? detail : "";
        }
    }
}
