package com.retroeditor.service.build;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import com.retroeditor.model.ConfigModel;

/**
 * Localiza los toolchains y ejecutables que usa la compilación: las copias integradas en
 * {@code libs/devkits} y {@code libs/emulators}, las rutas configuradas por el usuario
 * y los comandos disponibles en el {@code PATH}.
 *
 * <p>La carpeta base (raíz de la instalación) y el sistema operativo se inyectan para
 * poder probarlo con carpetas temporales; el constructor por defecto usa
 * {@code user.dir}, igual que el resto de la aplicación.</p>
 */
public final class ToolchainLocator {

    private static final String COMPILER_Z88DK = "z88dk";
    private static final String LEGACY_SPECTRUM = "Spectrum";

    private final Path baseDir;
    private final boolean windows;
    private final Predicate<String> pathLookup;
    private final BuildArtifactService buildArtifactService = new BuildArtifactService();

    public ToolchainLocator() {
        this(Path.of(System.getProperty("user.dir")), isWindowsHost(), null);
    }

    /**
     * @param pathLookup comprueba si un comando sin ruta existe en el {@code PATH};
     *                   {@code null} para usar {@code where} / {@code command -v}.
     */
    ToolchainLocator(Path baseDir, boolean windows, Predicate<String> pathLookup) {
        this.baseDir = Objects.requireNonNull(baseDir, "baseDir");
        this.windows = windows;
        this.pathLookup = pathLookup != null ? pathLookup : this::probePath;
    }

    public static boolean isWindowsHost() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public boolean isWindows() {
        return windows;
    }

    // ---- Copias integradas en libs/ ----

    /** {@code libs/devkits/gbdk/bin} si contiene {@code lcc}. */
    public Optional<File> bundledGbdkBin() {
        return bundledBin("libs/devkits/gbdk/bin", "lcc");
    }

    /** {@code libs/devkits/z88dk/bin} si contiene {@code zcc}. */
    public Optional<File> bundledZ88dkBin() {
        return bundledBin("libs/devkits/z88dk/bin", "zcc");
    }

    /** {@code libs/devkits/cc65/bin} si contiene {@code cl65}. */
    public Optional<File> bundledCc65Bin() {
        return bundledBin("libs/devkits/cc65/bin", "cl65");
    }

    /**
     * Primer {@code .jar} (por orden de nombre) de {@code libs/emulators} cuyo nombre empieza
     * por el prefijo, buscando también en subcarpetas que empiecen por él.
     */
    public Optional<File> bundledEmulatorJar(String prefix) {
        File libsDir = baseDir.resolve("libs/emulators").toFile();
        if (!libsDir.isDirectory()) return Optional.empty();

        String prefixLower = prefix.toLowerCase(Locale.ROOT);
        List<File> matches = new ArrayList<>(jarsStartingWith(libsDir, prefixLower));
        File[] subDirs = libsDir.listFiles(File::isDirectory);
        if (subDirs != null) {
            for (File subDir : subDirs) {
                if (subDir.getName().toLowerCase(Locale.ROOT).startsWith(prefixLower)) {
                    matches.addAll(jarsStartingWith(subDir, prefixLower));
                }
            }
        }
        if (matches.isEmpty()) return Optional.empty();

        Collections.sort(matches);
        return Optional.of(matches.get(0));
    }

    private Optional<File> bundledBin(String relativeDir, String executable) {
        File binDir = baseDir.resolve(relativeDir).toFile();
        if (!binDir.isDirectory()) return Optional.empty();
        File exe = new File(binDir, windows ? executable + ".exe" : executable);
        return exe.isFile() ? Optional.of(binDir) : Optional.empty();
    }

    private static List<File> jarsStartingWith(File dir, String prefixLower) {
        File[] found = dir.listFiles((d, name) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            return lower.startsWith(prefixLower) && lower.endsWith(".jar");
        });
        return found != null ? Arrays.asList(found) : List.of();
    }

    // ---- Ejecutables y rutas configuradas ----

    /**
     * Ruta absoluta del ejecutable dentro de la carpeta bin: prueba {@code .exe}, {@code .bat}
     * y sin extensión; si no existe ninguno, devuelve la ruta sin extensión (PATHEXT la resolverá).
     */
    public String compilerExecutable(String configuredBinDir, String baseName) {
        File binDir = new File(normalizeConfiguredPath(configuredBinDir));
        for (String candidate : new String[] { baseName + ".exe", baseName + ".bat", baseName }) {
            File compiler = new File(binDir, candidate);
            if (compiler.isFile()) {
                return compiler.getAbsolutePath();
            }
        }
        return new File(binDir, baseName).getAbsolutePath();
    }

    /** Quita espacios y comillas envolventes de una ruta escrita por el usuario. */
    public static String normalizeConfiguredPath(String configuredPath) {
        if (configuredPath == null) return "";
        String normalized = configuredPath.trim();
        if (normalized.length() >= 2 && normalized.startsWith("\"") && normalized.endsWith("\"")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        return normalized;
    }

    /**
     * Indica si un comando existe: si lleva ruta, comprueba el fichero; si no, lo busca
     * en el {@code PATH}.
     */
    public boolean isCommandAvailable(String command) {
        if (command == null || command.isBlank()) return false;
        if (command.contains("/") || command.contains("\\")) {
            return new File(command).isFile();
        }
        return pathLookup.test(command);
    }

    /** {@code make} configurado o, si no hay, el primero disponible ({@code mingw32-make} en Windows). */
    public Optional<String> makeExecutable(String configuredExecutable) {
        String configured = normalizeConfiguredPath(configuredExecutable);
        if (!configured.isBlank()) {
            return Optional.of(configured);
        }
        List<String> candidates = windows ? List.of("mingw32-make", "make") : List.of("make");
        return candidates.stream().filter(this::isCommandAvailable).findFirst();
    }

    /**
     * Añade una carpeta al principio del {@code PATH} del entorno si existe y no está ya
     * (comparación sin distinguir mayúsculas, como en Windows).
     */
    public static void prependToPath(Map<String, String> environment, String configuredPath) {
        if (environment == null) return;

        String cleanPath = normalizeConfiguredPath(configuredPath);
        if (cleanPath.isBlank() || !new File(cleanPath).isDirectory()) return;

        String currentPath = environment.get("PATH");
        if (currentPath == null || currentPath.isBlank()) {
            environment.put("PATH", cleanPath);
            return;
        }
        for (String part : currentPath.split(Pattern.quote(File.pathSeparator))) {
            if (cleanPath.equalsIgnoreCase(part)) {
                return;
            }
        }
        environment.put("PATH", cleanPath + File.pathSeparator + currentPath);
    }

    // ---- z88dk ----

    public static boolean isZ88dkCompiler(String compiler) {
        return COMPILER_Z88DK.equalsIgnoreCase(compiler) || LEGACY_SPECTRUM.equalsIgnoreCase(compiler);
    }

    /**
     * Carpeta bin de z88dk configurada para el perfil activo ({@code cpc_bin}, {@code sms_bin},
     * {@code gg_bin}, {@code msx_bin}); si no hay, la general {@code spectrum_bin}.
     */
    public String configuredZ88dkBin(ConfigModel configModel, String selectedCompiler) {
        if (isZ88dkCompiler(selectedCompiler)) {
            String profile = buildArtifactService.normalizeZ88dkProfile(
                configModel.getConfigProperty("z88dk_profile", "spectrum"));
            String profileBinKey = switch (profile) {
                case "cpc" -> "cpc_bin";
                case "sms" -> "sms_bin";
                case "gg" -> "gg_bin";
                case "msx" -> "msx_bin";
                default -> null;
            };
            if (profileBinKey != null) {
                String profileBin = configModel.getConfigProperty(profileBinKey, "");
                if (profileBin != null && !profileBin.isBlank()) {
                    return profileBin;
                }
            }
        }
        return configModel.getConfigProperty("spectrum_bin", "");
    }

    /**
     * Carpeta bin de z88dk a usar: la configurada si contiene {@code zcc}; si no, la
     * integrada; si tampoco hay, la configurada tal cual (puede ser vacía).
     */
    public String effectiveZ88dkBin(ConfigModel configModel, String selectedCompiler) {
        String configured = configuredZ88dkBin(configModel, selectedCompiler);
        if (hasZccExecutable(configured)) return normalizeConfiguredPath(configured);
        return bundledZ88dkBin()
            .map(File::getAbsolutePath)
            .orElseGet(() -> normalizeConfiguredPath(configured));
    }

    /**
     * Carpetas que se anteponen al {@code PATH} al compilar con {@code selectedCompiler}:
     * zcc necesita encontrar sus herramientas (z88dk-z80asm, zsdcc...) y los Makefile llaman
     * a zcc/lcc por nombre. Las entradas vacías o inexistentes las ignora {@link #prependToPath}.
     */
    public List<String> compilerPathPrepend(String selectedCompiler, ConfigModel configModel) {
        List<String> paths = new ArrayList<>();
        if (isZ88dkCompiler(selectedCompiler)) {
            paths.add(effectiveZ88dkBin(configModel, selectedCompiler));
        }
        if (CompileCommandService.isGccCompiler(selectedCompiler)) {
            paths.add(configModel.getConfigProperty("gcc_bin", ""));
        }
        if (MakeBuildService.isMakeCompiler(selectedCompiler)) {
            bundledGbdkBin().ifPresent(gbdkBinDir -> paths.add(gbdkBinDir.getAbsolutePath()));
            paths.add(effectiveZ88dkBin(configModel, selectedCompiler));
        }
        return paths;
    }

    /** {@code lib/config} de z88dk a partir de su raíz, de {@code bin} o de una subcarpeta de {@code bin}. */
    public Optional<File> z88dkConfigDir(String z88dkBin) {
        String clean = normalizeConfiguredPath(z88dkBin);
        if (clean.isBlank()) return Optional.empty();

        List<File> roots = new ArrayList<>();
        File dir = new File(clean);
        for (int level = 0; level < 3 && dir != null; level++) {
            roots.add(dir);
            dir = dir.getParentFile();
        }
        return roots.stream()
            .map(root -> new File(root, "lib/config"))
            .filter(File::isDirectory)
            .findFirst();
    }

    /** Busca un fichero del toolchain subiendo hasta tres niveles desde el ejecutable (bin → raíz). */
    public Optional<File> findToolchainFile(String compilerExecutable, String relativePath) {
        String configured = normalizeConfiguredPath(compilerExecutable);
        if (configured.isEmpty()) return Optional.empty();

        File dir = new File(configured).getParentFile();
        for (int level = 0; level < 3 && dir != null; level++) {
            File candidate = new File(dir, relativePath);
            if (candidate.isFile()) return Optional.of(candidate);
            dir = dir.getParentFile();
        }
        return Optional.empty();
    }

    private boolean hasZccExecutable(String binDir) {
        String clean = normalizeConfiguredPath(binDir);
        if (clean.isBlank()) return false;

        File base = new File(clean);
        for (String candidate : new String[] { "zcc.exe", "zcc", "bin/zcc.exe", "bin/zcc" }) {
            if (new File(base, candidate).isFile()) return true;
        }
        return false;
    }

    // ---- cc65 ----

    /** {@code <cc65>/cfg/atari-asm-xex.cfg}, necesario para ensamblador de Atari. */
    public Optional<File> cc65AtariAsmConfig(String cl65Path) {
        return cc65Root(cl65Path)
            .map(root -> new File(new File(root, "cfg"), "atari-asm-xex.cfg"))
            .filter(File::isFile);
    }

    /** {@code <cc65>/asminc}, si existe. */
    public Optional<File> cc65AsmIncludeDir(String cl65Path) {
        return cc65Root(cl65Path)
            .map(root -> new File(root, "asminc"))
            .filter(File::isDirectory);
    }

    private static Optional<File> cc65Root(String cl65Path) {
        File binDir = new File(cl65Path).getParentFile();
        return Optional.ofNullable(binDir != null ? binDir.getParentFile() : null);
    }

    // ---- PATH ----

    private boolean probePath(String command) {
        Process probe = null;
        try {
            ProcessBuilder pb = windows
                // El nombre va como argumento propio, nunca dentro del texto que interpreta un shell.
                ? new ProcessBuilder("where", command)
                : new ProcessBuilder("sh", "-c", "command -v \"$1\"", "sh", command);
            pb.redirectErrorStream(true);
            probe = pb.start();
            return probe.waitFor() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            return false;
        } finally {
            if (probe != null) {
                probe.destroy();
            }
        }
    }
}
