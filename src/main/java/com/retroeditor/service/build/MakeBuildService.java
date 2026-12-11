package com.retroeditor.service.build;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.util.CompilerArgs;

/**
 * Compilación con Makefile: decide cuándo usarla, localiza el Makefile y {@code make},
 * arma el comando y el entorno ({@code OUT_DIR}, {@code ZCCCFG}, {@code Z88DK_PATH}) y,
 * al terminar, mueve a {@code out/} los artefactos que el Makefile deja en la carpeta de trabajo.
 *
 * <p>No ejecuta nada ni depende de JavaFX.</p>
 */
public final class MakeBuildService {

    public static final String COMPILER_MAKEFILE = "Makefile";

    private static final List<String> MAKEFILE_NAMES = List.of("Makefile", "makefile", "GNUmakefile");

    /** Extensiones de artefacto que se mueven a {@code out/} tras un {@code make} correcto. */
    static final Set<String> OUTPUT_EXTENSIONS = Set.of(
        "gb", "gbc", "tap", "tzx", "sna", "z80", "cdt", "wav", "dsk", "edsk", "rom", "bin", "ihx", "map", "sym", "noi"
    );

    /** Resultado de preparar un {@code make}. */
    public sealed interface MakePlan {
        /**
         * @param z88dkConfigMissing hay una carpeta de z88dk pero no se encontró su {@code lib/config}
         */
        record Ready(File makefile,
                     File workingDirectory,
                     File outputDirectory,
                     List<String> command,
                     Map<String, String> environment,
                     boolean z88dkConfigMissing) implements MakePlan {
            public Ready {
                command = List.copyOf(command);
                environment = Collections.unmodifiableMap(new LinkedHashMap<>(environment));
            }
        }

        record Failed(BuildProblem problem, String detail) implements MakePlan {
            public Failed {
                Objects.requireNonNull(problem, "problem");
                detail = detail != null ? detail : "";
            }
        }
    }

    /** Artefactos movidos a {@code out/} y los que no se pudieron mover (nombre y motivo). */
    public record Relocation(int moved, List<String> failures) {
        public Relocation {
            failures = List.copyOf(failures);
        }
    }

    private final ToolchainLocator toolchains;
    private final CompileCommandService compileCommandService;
    private final CompilerArgs compilerArgs = new CompilerArgs();

    public MakeBuildService(ToolchainLocator toolchains, CompileCommandService compileCommandService) {
        this.toolchains = Objects.requireNonNull(toolchains, "toolchains");
        this.compileCommandService = Objects.requireNonNull(compileCommandService, "compileCommandService");
    }

    public static boolean isMakeCompiler(String compiler) {
        return compiler != null && COMPILER_MAKEFILE.equalsIgnoreCase(compiler);
    }

    /**
     * Se compila con make si está seleccionado como compilador, si el fichero abierto es un
     * Makefile o si el proyecto tiene uno en su raíz.
     */
    public boolean shouldUseMakeBuild(String selectedCompiler, File selectedFile, File projectRootDir) {
        return isMakeCompiler(selectedCompiler)
            || isMakefileFile(selectedFile)
            || findMakefile(projectRootDir).isPresent();
    }

    public static boolean isMakefileFile(File file) {
        if (file == null || !file.isFile()) return false;

        String name = file.getName();
        return "makefile".equalsIgnoreCase(name)
            || "gnumakefile".equalsIgnoreCase(name)
            || "makefile.mk".equalsIgnoreCase(name)
            || "makefile.mak".equalsIgnoreCase(name);
    }

    /** {@code Makefile}, {@code makefile} o {@code GNUmakefile} en la carpeta, en ese orden. */
    public Optional<File> findMakefile(File directory) {
        if (directory == null || !directory.isDirectory()) return Optional.empty();
        return MAKEFILE_NAMES.stream()
            .map(name -> new File(directory, name))
            .filter(File::isFile)
            .findFirst();
    }

    /** Raíz del proyecto; si no hay, la carpeta del fichero abierto; si tampoco, {@code user.dir}. */
    public File workingDirectory(File selectedFile, File projectRootDir) {
        if (projectRootDir != null && projectRootDir.isDirectory()) return projectRootDir;
        if (selectedFile != null && selectedFile.getParentFile() != null) return selectedFile.getParentFile();
        return new File(System.getProperty("user.dir"));
    }

    /**
     * Prepara {@code make -f <Makefile> [target] [extra] OUT_DIR=... OUTPUT_DIR=... BUILD_DIR=...}.
     *
     * @param selectedCompiler compilador configurado (decide qué carpeta de z88dk se usa para ZCCCFG)
     * @param target           objetivo de make; vacío o {@code null} para el objetivo por defecto
     */
    public MakePlan plan(File selectedFile, File projectRootDir, ConfigModel configModel,
                         String selectedCompiler, String target) {
        Objects.requireNonNull(configModel, "configModel");

        File workingDirectory = workingDirectory(selectedFile, projectRootDir);
        Optional<File> makefile = findMakefile(workingDirectory);
        if (makefile.isEmpty()) {
            return new MakePlan.Failed(BuildProblem.MAKEFILE_NOT_FOUND,
                workingDirectory != null ? workingDirectory.getAbsolutePath() : "");
        }

        Optional<String> makeExecutable = toolchains.makeExecutable(configModel.getConfigProperty("make_executable", ""))
            .filter(exe -> !exe.isBlank());
        if (makeExecutable.isEmpty()) {
            return new MakePlan.Failed(BuildProblem.MAKE_NOT_FOUND, "");
        }

        File outputDir = compileCommandService.outputDirectory(
            makefile.get(), projectRootDir != null ? projectRootDir : workingDirectory);
        String outPath = outputDir.getAbsolutePath();

        List<String> cmd = new ArrayList<>();
        cmd.add(makeExecutable.get());
        cmd.add("-f");
        cmd.add(makefile.get().getAbsolutePath());
        if (target != null && !target.isBlank()) {
            cmd.add(target.trim());
        }
        compilerArgs.addExtraArgs(cmd, configModel.getConfigProperty("make_extra_args", ""));
        // Variables de salida inyectadas por CLI: útil cuando el Makefile las usa para rutas de artefactos.
        cmd.add("OUT_DIR=" + outPath);
        cmd.add("OUTPUT_DIR=" + outPath);
        cmd.add("BUILD_DIR=" + outPath);

        Map<String, String> environment = new LinkedHashMap<>();
        environment.put("OUT_DIR", outPath);

        boolean z88dkConfigMissing = false;
        String z88dkBin = toolchains.effectiveZ88dkBin(configModel, selectedCompiler);
        Optional<File> zccCfgDir = toolchains.z88dkConfigDir(z88dkBin);
        if (zccCfgDir.isPresent()) {
            environment.put("ZCCCFG", zccCfgDir.get().getAbsolutePath());

            File libDir = zccCfgDir.get().getParentFile();
            File z88dkRoot = libDir != null ? libDir.getParentFile() : null;
            if (z88dkRoot != null && z88dkRoot.isDirectory()) {
                environment.put("Z88DK_PATH", z88dkRoot.getAbsolutePath());
            }
        } else if (z88dkBin != null && !z88dkBin.isBlank()) {
            z88dkConfigMissing = true;
        }

        return new MakePlan.Ready(makefile.get(), workingDirectory, outputDir, cmd, environment, z88dkConfigMissing);
    }

    /**
     * Mueve a {@code out/} los ficheros de la carpeta de trabajo con extensión de artefacto
     * (ROMs, cintas, discos, mapas de símbolos...), reemplazando los que ya hubiera.
     */
    public Relocation relocateArtifacts(File workingDirectory, File outputDir) {
        if (workingDirectory == null || outputDir == null || !workingDirectory.isDirectory() || !outputDir.isDirectory()) {
            return new Relocation(0, List.of());
        }

        File[] files = workingDirectory.listFiles();
        if (files == null || files.length == 0) return new Relocation(0, List.of());

        int moved = 0;
        List<String> failures = new ArrayList<>();
        for (File candidate : files) {
            if (candidate == null || !candidate.isFile()) continue;
            if (candidate.getParentFile() != null && candidate.getParentFile().equals(outputDir)) continue;
            if (!OUTPUT_EXTENSIONS.contains(extensionOf(candidate))) continue;

            File target = new File(outputDir, candidate.getName());
            if (target.equals(candidate)) continue;

            try {
                Files.move(candidate.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                moved++;
            } catch (Exception ex) {
                failures.add(candidate.getName() + " (" + ex.getMessage() + ")");
            }
        }
        return new Relocation(moved, failures);
    }

    private static String extensionOf(File file) {
        String name = file.getName();
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) return "";
        return name.substring(idx + 1).toLowerCase(Locale.ROOT);
    }
}
