package com.retroeditor.service.build;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.retroeditor.model.ConfigModel;

/**
 * Decide qué emulador se lanza y con qué fichero, sin tocar procesos ni la UI.
 *
 * <p>Cubre los dos caminos de ejecución: F6/Play tras compilar
 * ({@link #resolveForSource}) y abrir una ROM existente desde el explorador
 * ({@link #platformForRom}). El lanzamiento del proceso sigue en
 * {@code BuildController}, que necesita la ventana y la consola.
 */
public class RunTargetService {

    /** Emuladores que sabe lanzar Samaruc, con el nombre que se guarda en la configuración. */
    public enum Emulator {
        EMULICIOUS("Emulicious"),
        JSPECCY("JSpeccy"),
        CAP32("Cap32"),
        ALTIRRA("Altirra"),
        VICE("VICE"),
        OPENMSX("openMSX"),
        MESEN("Mesen");

        private final String configName;

        Emulator(String configName) {
            this.configName = configName;
        }

        public String configName() {
            return configName;
        }

        /**
         * Emulador para un valor de configuración, sin distinguir mayúsculas. Migra el
         * antiguo {@code CPCBoxWeb} a Caprice32 mediante
         * {@link ConfigModel#normalizeEmulatorSelection}.
         */
        public static Optional<Emulator> fromConfigName(String value) {
            String normalized = ConfigModel.normalizeEmulatorSelection(value);
            if (normalized == null) return Optional.empty();
            return Arrays.stream(values())
                .filter(emulator -> emulator.configName.equalsIgnoreCase(normalized))
                .findFirst();
        }
    }

    /**
     * Plataforma de un artefacto ejecutable. El orden de declaración importa: al
     * abrir una ROM gana la primera plataforma que admite la extensión
     * ({@code .dsk} es MSX antes que CPC, {@code .sna} Spectrum antes que CPC y
     * {@code .tap} Spectrum antes que C64).
     */
    public enum Platform {
        GAMEBOY(Emulator.EMULICIOUS, "gb", "gbc"),
        SPECTRUM(Emulator.JSPECCY, "tap", "tzx", "sna", "z80"),
        SMS(Emulator.EMULICIOUS, "sms", "gg"),
        MSX(Emulator.OPENMSX, "rom", "bin", "dsk", "ds2"),
        NES(Emulator.MESEN, "nes"),
        CPC(Emulator.CAP32, "cdt", "wav", "dsk", "edsk", "voc", "cpr", "sna"),
        ATARI(Emulator.ALTIRRA, "xex", "atr", "com", "exe"),
        C64(Emulator.VICE, "prg", "d64", "t64", "tap", "crt");

        private final Emulator emulator;
        private final List<String> extensions;

        Platform(Emulator emulator, String... extensions) {
            this.emulator = emulator;
            this.extensions = List.of(extensions);
        }

        public Emulator emulator() {
            return emulator;
        }

        /** Extensiones sin punto y en minúsculas. */
        public List<String> extensions() {
            return extensions;
        }

        public boolean accepts(String extension) {
            return extensions.contains(extension);
        }
    }

    /** Artefacto listo para lanzar y la plataforma con la que se ejecuta. */
    public record RunTarget(Platform platform, File artifact) {
        public RunTarget {
            Objects.requireNonNull(platform, "platform");
            Objects.requireNonNull(artifact, "artifact");
        }

        public Emulator emulator() {
            return platform.emulator();
        }
    }

    /** Resultado de buscar qué ejecutar tras compilar. */
    public sealed interface Resolution permits Found, Missing, Unsupported {
    }

    public record Found(RunTarget target) implements Resolution {
    }

    /**
     * No hay artefacto compilado para la plataforma. {@code expected} es el fichero
     * que conviene nombrar en el mensaje: la ROM esperada en Game Boy y el
     * {@code .cpc} que z88dk genera sin {@code -create-app} en CPC; {@code null}
     * en el resto.
     */
    public record Missing(Platform platform, File expected) implements Resolution {
    }

    /** El emulador configurado no corresponde a ningún emulador conocido. */
    public record Unsupported(String emulatorName) implements Resolution {
    }

    /** Extensiones que Caprice32 carga como medio. */
    private static final Set<String> CAP32_MEDIA_EXTENSIONS = Set.of("dsk", "cdt", "voc", "cpr", "sna", "zip");

    /** Extensiones que se publican como artefactos de release (ver {@link #buildArtifacts}). */
    private static final Set<String> RELEASE_ARTIFACT_EXTENSIONS = releaseArtifactExtensions();

    private static final String COMPILER_Z88DK = "z88dk";
    private static final String COMPILER_LEGACY_SPECTRUM = "Spectrum";
    private static final String COMPILER_CC65 = "cc65";

    private final BuildArtifactService artifacts;
    private final CompileCommandService compileCommands;
    private final CpcDiskImageService cpcDiskImages;

    public RunTargetService(BuildArtifactService artifacts,
                            CompileCommandService compileCommands,
                            CpcDiskImageService cpcDiskImages) {
        this.artifacts = Objects.requireNonNull(artifacts, "artifacts");
        this.compileCommands = Objects.requireNonNull(compileCommands, "compileCommands");
        this.cpcDiskImages = Objects.requireNonNull(cpcDiskImages, "cpcDiskImages");
    }

    /**
     * Emulador por defecto para el compilador elegido, cuando el usuario no ha fijado
     * {@code emulador_seleccionado}.
     */
    public Emulator defaultEmulator(String compiler, String z88dkProfile, String cc65Target) {
        if (isZ88dkCompiler(compiler)) {
            String profile = artifacts.normalizeZ88dkProfile(z88dkProfile);
            if (BuildArtifactService.Z88DK_PROFILE_CPC.equals(profile)) return Emulator.CAP32;
            if (BuildArtifactService.Z88DK_PROFILE_MSX.equals(profile)) return Emulator.OPENMSX;
            if (BuildArtifactService.Z88DK_PROFILE_SMS.equals(profile)
                    || BuildArtifactService.Z88DK_PROFILE_GAME_GEAR.equals(profile)) {
                return Emulator.EMULICIOUS;
            }
            return Emulator.JSPECCY;
        }
        if (COMPILER_CC65.equalsIgnoreCase(compiler)) {
            String target = artifacts.normalizeCc65Target(cc65Target);
            if (BuildArtifactService.CC65_TARGET_C64.equals(target)) return Emulator.VICE;
            if (BuildArtifactService.CC65_TARGET_NES.equals(target)) return Emulator.MESEN;
            return Emulator.ALTIRRA;
        }
        return Emulator.EMULICIOUS;
    }

    /**
     * Qué lanzar tras compilar {@code sourceFile}.
     *
     * @param selectedEmulator valor de {@code emulador_seleccionado} (admite el legado {@code CPCBoxWeb})
     * @param compiler         compilador seleccionado
     * @param z88dkProfile     perfil z88dk configurado; solo cuenta si el compilador es z88dk
     * @param cc65Target       target cc65 configurado; solo cuenta si el compilador es cc65
     */
    public Resolution resolveForSource(String selectedEmulator,
                                       String compiler,
                                       String z88dkProfile,
                                       String cc65Target,
                                       File sourceFile,
                                       File projectRootDir) {
        Optional<Platform> platform = platformForSource(selectedEmulator, compiler, z88dkProfile, cc65Target);
        if (platform.isEmpty()) {
            return new Unsupported(selectedEmulator);
        }
        return resolveArtifact(platform.get(), sourceFile, projectRootDir, z88dkProfileFor(compiler, z88dkProfile));
    }

    /**
     * Plataforma que se ejecuta con el emulador elegido. Emulicious sirve a Game Boy y a
     * SMS/Game Gear según el perfil z88dk. Con cc65, el target manda sobre Altirra/VICE
     * cuando el emulador elegido no es de los que tienen plataforma propia. C64 se
     * comprueba primero: con cc65 y target {@code c64} se usa VICE aunque esté elegido
     * Altirra, que no puede abrir un {@code .prg}.
     */
    public Optional<Platform> platformForSource(String selectedEmulator,
                                                String compiler,
                                                String z88dkProfile,
                                                String cc65Target) {
        Optional<Emulator> emulator = Emulator.fromConfigName(selectedEmulator);
        if (emulator.isPresent()) {
            switch (emulator.get()) {
                case EMULICIOUS:
                    String profile = z88dkProfileFor(compiler, z88dkProfile);
                    boolean sms = BuildArtifactService.Z88DK_PROFILE_SMS.equals(profile)
                        || BuildArtifactService.Z88DK_PROFILE_GAME_GEAR.equals(profile);
                    return Optional.of(sms ? Platform.SMS : Platform.GAMEBOY);
                case OPENMSX:
                    return Optional.of(Platform.MSX);
                case MESEN:
                    return Optional.of(Platform.NES);
                case JSPECCY:
                    return Optional.of(Platform.SPECTRUM);
                case CAP32:
                    return Optional.of(Platform.CPC);
                default:
                    break;
            }
        }

        boolean cc65 = COMPILER_CC65.equalsIgnoreCase(compiler);
        String target = artifacts.normalizeCc65Target(cc65Target);
        if (emulator.orElse(null) == Emulator.VICE || (cc65 && BuildArtifactService.CC65_TARGET_C64.equals(target))) {
            return Optional.of(Platform.C64);
        }
        if (emulator.orElse(null) == Emulator.ALTIRRA || (cc65 && BuildArtifactService.CC65_TARGET_ATARI.equals(target))) {
            return Optional.of(Platform.ATARI);
        }
        if (cc65 && BuildArtifactService.CC65_TARGET_NES.equals(target)) {
            return Optional.of(Platform.NES);
        }
        return Optional.empty();
    }

    /** Busca en {@code out/} el artefacto compilado de {@code sourceFile} para la plataforma. */
    public Resolution resolveArtifact(Platform platform, File sourceFile, File projectRootDir, String z88dkProfile) {
        File outputDir = compileCommands.outputDirectory(sourceFile, projectRootDir);
        switch (platform) {
            case GAMEBOY: {
                // Solo la ROM con el nombre del fuente: sin recurrir a la más reciente.
                File rom = outputFile(platform, sourceFile, outputDir, ".gb");
                return rom.exists() ? found(platform, rom) : new Missing(platform, rom);
            }
            case SPECTRUM:
                return firstExisting(platform, sourceFile, outputDir, List.of(".tap", ".tzx", ".sna", ".z80"), List.of());
            case SMS: {
                List<String> extensions = artifacts.smsRomExtensions(z88dkProfile);
                // El fallback respeta la preferencia: un .gg reciente no tapa al .sms en SMS y viceversa.
                for (String extension : extensions) {
                    File artifact = outputFile(platform, sourceFile, outputDir, extension);
                    if (artifact.exists()) return found(platform, artifact);
                }
                for (String extension : extensions) {
                    File newest = newestArtifact(outputDir, List.of(bare(extension)));
                    if (newest != null) return found(platform, newest);
                }
                return new Missing(platform, null);
            }
            case MSX:
                return firstExisting(platform, sourceFile, outputDir, List.of(".rom", ".dsk"), Platform.MSX.extensions());
            case CPC: {
                // Caprice32 prefiere el cartucho .cpr (lo que produce -subtype=cpr) y luego el resto.
                Resolution resolution = firstExisting(platform, sourceFile, outputDir,
                    List.of(".cpr", ".dsk", ".cdt", ".voc", ".sna"), Platform.CPC.extensions());
                if (resolution instanceof Missing) {
                    return new Missing(platform, outputFile(platform, sourceFile, outputDir, ".cpc"));
                }
                return resolution;
            }
            case NES:
                return cc65Artifact(platform, sourceFile, outputDir, BuildArtifactService.CC65_TARGET_NES);
            case ATARI:
                return cc65Artifact(platform, sourceFile, outputDir, BuildArtifactService.CC65_TARGET_ATARI);
            case C64:
                return cc65Artifact(platform, sourceFile, outputDir, BuildArtifactService.CC65_TARGET_C64);
            default:
                throw new IllegalStateException("Plataforma sin resolver: " + platform);
        }
    }

    /** Plataforma con la que se abre una ROM existente, según su extensión. */
    public Optional<Platform> platformForRom(File romFile) {
        if (romFile == null) return Optional.empty();
        String extension = extensionOf(romFile);
        return Arrays.stream(Platform.values())
            .filter(platform -> platform.accepts(extension))
            .findFirst();
    }

    /** Fichero existente que Samaruc sabe abrir en algún emulador. */
    public boolean isSupportedRom(File file) {
        return file != null && file.isFile() && platformForRom(file).isPresent();
    }

    /** Caprice32 solo carga como medio .dsk, .cdt, .voc, .cpr, .sna y .zip. */
    public boolean isCap32Medium(File file) {
        return CAP32_MEDIA_EXTENSIONS.contains(extensionOf(file));
    }

    /**
     * Artefactos compilados en {@code out/} del proyecto, del más reciente al más antiguo.
     * Se usan para publicar releases en GitHub.
     */
    public List<File> buildArtifacts(File projectRootDir) {
        File outputDir = compileCommands.outputDirectory(null, projectRootDir);
        File[] files = outputDir != null ? outputDir.listFiles() : null;
        if (files == null) return List.of();

        List<File> result = new ArrayList<>();
        for (File file : files) {
            if (file.isFile() && RELEASE_ARTIFACT_EXTENSIONS.contains(extensionOf(file))) {
                result.add(file);
            }
        }
        result.sort(Comparator.comparingLong(File::lastModified).reversed());
        return result;
    }

    /** Extensión en minúsculas y sin punto; cadena vacía si no tiene. */
    public static String extensionOf(File file) {
        if (file == null) return "";
        String name = file.getName();
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) return "";
        return name.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    // ---- Implementación ----

    private Resolution cc65Artifact(Platform platform, File sourceFile, File outputDir, String cc65Target) {
        List<String> extensions = artifacts.cc65ArtifactExtensions(cc65Target);
        return firstExisting(platform, sourceFile, outputDir, extensions, extensions.stream().map(RunTargetService::bare).toList());
    }

    /**
     * Primer {@code <fuente>.<ext>} existente en el orden dado y, si no hay, el fichero
     * más reciente de {@code out/} con alguna de {@code fallbackExtensions}.
     */
    private Resolution firstExisting(Platform platform,
                                     File sourceFile,
                                     File outputDir,
                                     List<String> extensions,
                                     List<String> fallbackExtensions) {
        for (String extension : extensions) {
            File artifact = outputFile(platform, sourceFile, outputDir, extension);
            if (artifact.exists()) return found(platform, artifact);
        }
        if (!fallbackExtensions.isEmpty()) {
            File newest = newestArtifact(outputDir, fallbackExtensions);
            if (newest != null) return found(platform, newest);
        }
        return new Missing(platform, null);
    }

    /**
     * {@code out/<base><extension>} con el mismo nombre base que usa la compilación: solo
     * CPC pasa a z88dk el nombre normalizado ({@link CpcDiskImageService#resolveOutputBaseName});
     * el resto, incluidos el {@code .sna} de Spectrum y el {@code .dsk} de MSX, usa el
     * nombre del fuente sin extensión.
     */
    File outputFile(Platform platform, File sourceFile, File outputDir, String extension) {
        String sourceName = sourceFile != null ? sourceFile.getName() : "program.c";
        String baseName = platform == Platform.CPC
            ? cpcDiskImages.resolveOutputBaseName(sourceName)
            : stripExtension(sourceName);
        return new File(outputDir, baseName + extension);
    }

    private static File newestArtifact(File outputDir, List<String> extensions) {
        if (outputDir == null || !outputDir.isDirectory()) return null;
        File[] candidates = outputDir.listFiles(file -> file.isFile() && extensions.contains(extensionOf(file)));
        if (candidates == null || candidates.length == 0) return null;

        File newest = candidates[0];
        for (int i = 1; i < candidates.length; i++) {
            if (candidates[i].lastModified() > newest.lastModified()) {
                newest = candidates[i];
            }
        }
        return newest;
    }

    private String z88dkProfileFor(String compiler, String z88dkProfile) {
        return isZ88dkCompiler(compiler)
            ? artifacts.normalizeZ88dkProfile(z88dkProfile)
            : BuildArtifactService.Z88DK_PROFILE_SPECTRUM;
    }

    private static boolean isZ88dkCompiler(String compiler) {
        return COMPILER_Z88DK.equalsIgnoreCase(compiler) || COMPILER_LEGACY_SPECTRUM.equalsIgnoreCase(compiler);
    }

    private static Found found(Platform platform, File artifact) {
        return new Found(new RunTarget(platform, artifact));
    }

    private static String bare(String extension) {
        if (extension == null) return "";
        String cleaned = extension.startsWith(".") ? extension.substring(1) : extension;
        return cleaned.toLowerCase(Locale.ROOT);
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(0, dot) : fileName;
    }

    /**
     * Mismo criterio que tenía {@code BuildController}: Game Boy, Spectrum, CPC, Atari,
     * C64 y {@code .rom}. Las ROM de SMS, Game Gear y NES no se incluyen todavía.
     */
    private static Set<String> releaseArtifactExtensions() {
        List<String> extensions = new ArrayList<>();
        for (Platform platform : List.of(Platform.GAMEBOY, Platform.SPECTRUM, Platform.CPC, Platform.ATARI, Platform.C64)) {
            extensions.addAll(platform.extensions());
        }
        extensions.add("rom");
        return Set.copyOf(extensions);
    }
}
