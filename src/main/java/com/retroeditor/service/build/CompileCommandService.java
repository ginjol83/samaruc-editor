package com.retroeditor.service.build;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.NativeGccBuildService;
import com.retroeditor.service.build.gbdk.GbdkBuildPlanner;
import com.retroeditor.service.build.gbdk.GbdkOptions;
import com.retroeditor.service.build.gbdk.GbdkPlatform;
import com.retroeditor.util.CompilerArgs;

/**
 * Construye los comandos de compilación de un fuente a partir de la configuración:
 * z88dk (Spectrum, CPC, SMS, Game Gear, MSX; C y ensamblador), cc65 (C y ensamblador de
 * Atari), GBDK (C y ensamblador) y gcc nativo (incremental).
 *
 * <p>No ejecuta nada ni depende de JavaFX: devuelve un {@link CompilePlan} que el
 * controlador muestra y lanza.</p>
 */
public final class CompileCommandService {

    public static final String COMPILER_GBDK = "GBDK";
    public static final String COMPILER_GCC = "gcc";
    public static final String COMPILER_CC65 = "cc65";

    /**
     * Ajuste que elige cómo se compila con GBDK: con el driver de Samaruc (por defecto) o con
     * {@code lcc}. El driver usa lcc por su cuenta si una opción no la sabe traducir.
     */
    public static final String GBDK_DRIVER_KEY = "gbdk_driver";
    public static final String GBDK_DRIVER_LCC = "lcc";
    public static final String GBDK_DRIVER_SAMARUC = "samaruc";

    static final String Z88DK_PROFILE_SPECTRUM = "spectrum";
    static final String Z88DK_PROFILE_CPC = "cpc";
    static final String Z88DK_PROFILE_SMS = "sms";
    static final String Z88DK_PROFILE_GAME_GEAR = "gg";
    static final String Z88DK_PROFILE_MSX = "msx";

    /**
     * Target zcc del Master System. El Game Gear comparte toolchain y se
     * distingue con {@code -subtype=gamegear}: z88dk no tiene target {@code +gg}.
     */
    private static final String Z88DK_TARGET_SMS = "+sms";

    /**
     * Fuente de apoyo del target CPC. La copia integrada de cpc_clib.lib no
     * incluye el modulo fcntl/writebyte.c que invoca stdio/fputc_callee.c, asi
     * que cualquier llamada a printf falla al enlazar con
     * "undefined symbol: writebyte".
     */
    private static final String Z88DK_CPC_SUPPORT_SOURCE = "libsrc/target/cpc/fcntl/writebyte.c";

    private static final String CC65_TARGET_ATARI = "atari";

    private final ToolchainLocator toolchains;
    private final BuildArtifactService buildArtifactService = new BuildArtifactService();
    private final CpcDiskImageService cpcDiskImageService = new CpcDiskImageService();
    private final NativeGccBuildService nativeGccBuildService = new NativeGccBuildService();
    private final CompilerArgs compilerArgs = new CompilerArgs();
    private final ProjectBuildService projectBuilds = new ProjectBuildService();

    public CompileCommandService() {
        this(new ToolchainLocator());
    }

    public CompileCommandService(ToolchainLocator toolchains) {
        this.toolchains = Objects.requireNonNull(toolchains, "toolchains");
    }

    /**
     * Carpeta {@code out/} de la compilación: la del proyecto si hay proyecto abierto, si no
     * la junto al fuente y, en último caso, la del directorio de trabajo.
     */
    public File outputDirectory(File sourceFile, File projectRootDir) {
        if (projectRootDir != null && projectRootDir.isDirectory()) {
            return new File(projectRootDir, "out");
        }
        File sourceParent = sourceFile != null ? sourceFile.getParentFile() : null;
        if (sourceParent != null) {
            return new File(sourceParent, "out");
        }
        return new File(new File(System.getProperty("user.dir")), "out");
    }

    /**
     * Prepara la compilación de {@code file} con el compilador seleccionado. Cualquier
     * compilador no reconocido se trata como GBDK, igual que hasta ahora.
     */
    public CompilePlan plan(File file, File projectRootDir, ConfigModel configModel, String selectedCompiler) {
        return plan(file, projectRootDir, configModel, selectedCompiler, false);
    }

    /**
     * Como {@link #plan(File, File, ConfigModel, String)}; con {@code debug}, GBDK compila con
     * {@code -debug} (genera el {@code .cdb} que lee el depurador de Emulicious).
     */
    public CompilePlan plan(File file, File projectRootDir, ConfigModel configModel, String selectedCompiler,
                            boolean debug) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(configModel, "configModel");

        File outputDir = outputDirectory(file, projectRootDir);
        File workingDirectory = file.getParentFile();

        if (isGccCompiler(selectedCompiler)) {
            return planGcc(file, projectRootDir, outputDir, workingDirectory, configModel);
        }
        BuildUnit unit = buildUnit(file, projectRootDir);
        if (ToolchainLocator.isZ88dkCompiler(selectedCompiler)) {
            return planZ88dk(unit, outputDir, workingDirectory, configModel, selectedCompiler);
        }
        if (COMPILER_CC65.equalsIgnoreCase(selectedCompiler)) {
            return planCc65(unit, outputDir, workingDirectory, configModel);
        }
        return planGbdk(unit, outputDir, workingDirectory, configModel, debug);
    }

    /**
     * Qué se compila: el fichero abierto solo o, si es una fuente de un proyecto con
     * {@code samaruc.json}, todas las fuentes del proyecto con el nombre del proyecto.
     */
    record BuildUnit(List<File> sources, String baseName, Optional<ProjectBuildService.ProjectBuild> project) {
        BuildUnit {
            sources = List.copyOf(sources);
        }

        File primary() {
            return sources.get(0);
        }

        boolean allAssembly() {
            return sources.stream().allMatch(CompileCommandService::isAssemblySource);
        }

        List<String> paths() {
            return sources.stream().map(File::getAbsolutePath).toList();
        }
    }

    BuildUnit buildUnit(File file, File projectRootDir) {
        Optional<ProjectBuildService.ProjectBuild> project = projectBuilds.forSource(file, projectRootDir);
        if (project.isPresent()) {
            return new BuildUnit(project.get().sources(), project.get().name(), project);
        }
        return new BuildUnit(List.of(file), outputBaseName(file.getName()), Optional.empty());
    }

    /**
     * Nombre base (sin extensión) de lo que genera compilar {@code sourceFile}: el del proyecto
     * si el fichero es una fuente de un proyecto con {@code samaruc.json}; si no, el del fichero.
     */
    public String outputBaseName(File sourceFile, File projectRootDir) {
        return projectBuilds.forSource(sourceFile, projectRootDir)
            .map(ProjectBuildService.ProjectBuild::name)
            .orElseGet(() -> outputBaseName(sourceFile != null ? sourceFile.getName() : "program.c"));
    }

    public static boolean isGccCompiler(String compiler) {
        return compiler != null && COMPILER_GCC.equalsIgnoreCase(compiler);
    }

    public static boolean isAssemblySource(File file) {
        if (file == null) return false;
        String name = file.getName().toLowerCase(Locale.ROOT);
        return name.endsWith(".asm") || name.endsWith(".s");
    }

    /** Etiqueta legible del perfil z88dk (para mensajes). */
    public String z88dkProfileLabel(String z88dkProfile) {
        String z = buildArtifactService.normalizeZ88dkProfile(z88dkProfile);
        if (Z88DK_PROFILE_CPC.equals(z)) return "CPC";
        if (Z88DK_PROFILE_SMS.equals(z)) return "SMS";
        if (Z88DK_PROFILE_GAME_GEAR.equals(z)) return "Game Gear";
        if (Z88DK_PROFILE_MSX.equals(z)) return "MSX";
        return "Spectrum";
    }

    /** Une un comando para mostrarlo, entrecomillando las partes con espacios o tabuladores. */
    public static String formatCommandForDisplay(List<String> cmd) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cmd.size(); i++) {
            if (i > 0) sb.append(' ');
            String part = cmd.get(i);
            boolean needsQuotes = part.contains(" ") || part.contains("\t");
            sb.append(needsQuotes ? '"' + part + '"' : part);
        }
        return sb.toString();
    }

    // ---- z88dk ----

    private CompilePlan planZ88dk(BuildUnit unit, File outputDir, File workingDirectory,
                                  ConfigModel configModel, String selectedCompiler) {
        String z88dkProfile = buildArtifactService.normalizeZ88dkProfile(
            configModel.getConfigProperty("z88dk_profile", Z88DK_PROFILE_SPECTRUM));
        boolean cpcProfile = Z88DK_PROFILE_CPC.equalsIgnoreCase(z88dkProfile);
        boolean spectrumAssembly = Z88DK_PROFILE_SPECTRUM.equalsIgnoreCase(z88dkProfile) && unit.allAssembly();
        String z88dkBin = toolchains.effectiveZ88dkBin(configModel, selectedCompiler);

        if (z88dkBin == null || z88dkBin.isBlank()) {
            return new CompilePlan.Failed(BuildProblem.Z88DK_NOT_CONFIGURED, z88dkProfileLabel(z88dkProfile));
        }

        String compiler = toolchains.compilerExecutable(z88dkBin, "zcc");
        String spectrumOutputBase = new File(
            outputDir,
            cpcProfile ? cpcDiskImageService.resolveOutputBaseName(unit.baseName()) : unit.baseName()
        ).getAbsolutePath();
        String z88dkTarget = normalizeZ88dkTarget(configModel.getConfigProperty(
            z88dkProfileKey(z88dkProfile, "target"),
            z88dkDefaultTarget(z88dkProfile)
        ));
        String z88dkExtraArgs = configModel.getConfigProperty(z88dkProfileKey(z88dkProfile, "extra_args"), "");

        List<String> cmd = new ArrayList<>();
        cmd.add(compiler);
        cmd.add(z88dkTarget);

        if (spectrumAssembly) {
            // Ensamblador Z80 puro: z88dk enlaza contra su CRT, llama a _main y
            // appmake genera un .tap arrancable con -create-app.
            cmd.add("-startup=0");
            compilerArgs.addMacroFlags(cmd, configModel.getConfigProperty(z88dkProfileKey(z88dkProfile, "defines"), ""));
            compilerArgs.addIncludeFlags(cmd, configModel.getConfigProperty(z88dkProfileKey(z88dkProfile, "includes"), ""));
            compilerArgs.addExtraArgs(cmd, z88dkExtraArgs);
            cmd.add("-o");
            cmd.add(spectrumOutputBase);
            cmd.addAll(unit.paths());
            cmd.add("-create-app");
        } else {
            String clibOption = configModel.getConfigProperty(
                z88dkProfileKey(z88dkProfile, "clib_option"),
                z88dkDefaultClib(z88dkProfile)
            );
            if (!Z88DK_PROFILE_SPECTRUM.equals(z88dkProfile)
                    && (clibOption == null || ConfigModel.Z88DK_CLIB_NEW.equalsIgnoreCase(clibOption.trim()))) {
                clibOption = ConfigModel.Z88DK_CLIB_DEFAULT;
            }
            boolean useCrtOrgCode = Boolean.parseBoolean(configModel.getConfigProperty(
                z88dkProfileKey(z88dkProfile, "use_pragma_crt_org_code_32768"),
                Z88DK_PROFILE_SPECTRUM.equals(z88dkProfile) ? "true" : "false"
            ));
            boolean useCreateApp = Boolean.parseBoolean(configModel.getConfigProperty(
                z88dkProfileKey(z88dkProfile, "create_app"),
                "true"
            ));
            String subtype = buildArtifactService.z88dkDefaultSubtype(z88dkProfile);

            if (subtype != null && !containsSubtypeArgument(z88dkExtraArgs)) {
                cmd.add("-subtype=" + subtype);
            }
            String clibArgument = z88dkClibArgument(clibOption);
            if (clibArgument != null) cmd.add(clibArgument);
            if (useCrtOrgCode) cmd.add("-pragma-define:CRT_ORG_CODE=32768");
            compilerArgs.addMacroFlags(cmd, configModel.getConfigProperty(z88dkProfileKey(z88dkProfile, "defines"), ""));
            compilerArgs.addIncludeFlags(cmd, configModel.getConfigProperty(z88dkProfileKey(z88dkProfile, "includes"), ""));
            compilerArgs.addExtraArgs(cmd, z88dkExtraArgs);
            cmd.add("-o");
            cmd.add(spectrumOutputBase);
            cmd.addAll(z88dkSupportSources(z88dkProfile, compiler));
            cmd.addAll(unit.paths());
            if (useCreateApp) cmd.add("-create-app");
        }

        return single(cmd, workingDirectory, outputDir);
    }

    private String z88dkClibArgument(String clibOption) {
        if (clibOption == null || clibOption.isBlank()) return "-clib=" + ConfigModel.Z88DK_CLIB_NEW;

        String normalized = clibOption.trim().toLowerCase(Locale.ROOT);
        if (ConfigModel.Z88DK_CLIB_NONE.equals(normalized)) {
            return null;
        }
        return ConfigModel.getSupportedZ88dkClibOptions().contains(normalized)
            ? "-clib=" + normalized
            : "-clib=" + ConfigModel.Z88DK_CLIB_NEW;
    }

    private static String normalizeZ88dkTarget(String target) {
        if (target == null || target.isBlank()) return "+zx";
        String normalized = target.trim();
        return normalized.startsWith("+") ? normalized : "+" + normalized;
    }

    private boolean containsSubtypeArgument(String extraArgs) {
        for (String arg : compilerArgs.splitQuotedArgs(extraArgs)) {
            if (arg != null && arg.toLowerCase(Locale.ROOT).startsWith("-subtype")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Devuelve la clave de configuracion del perfil z88dk para un sufijo dado.
     * Los perfiles usan prefijo propio (z88dk_cpc_*, z88dk_sms_*, ...) salvo el de
     * Spectrum, que es el legado sin prefijo (z88dk_target, z88dk_defines, ...).
     */
    private String z88dkProfileKey(String z88dkProfile, String suffix) {
        String z = buildArtifactService.normalizeZ88dkProfile(z88dkProfile);
        if (Z88DK_PROFILE_SPECTRUM.equals(z)) {
            return "z88dk_" + suffix;
        }
        return "z88dk_" + z + "_" + suffix;
    }

    private String z88dkDefaultTarget(String z88dkProfile) {
        String z = buildArtifactService.normalizeZ88dkProfile(z88dkProfile);
        if (Z88DK_PROFILE_CPC.equals(z)) return "+cpc";
        if (Z88DK_PROFILE_SMS.equals(z)) return "+sms";
        if (Z88DK_PROFILE_GAME_GEAR.equals(z)) return Z88DK_TARGET_SMS;
        if (Z88DK_PROFILE_MSX.equals(z)) return "+msx";
        return "+zx";
    }

    private String z88dkDefaultClib(String z88dkProfile) {
        return Z88DK_PROFILE_SPECTRUM.equals(buildArtifactService.normalizeZ88dkProfile(z88dkProfile))
            ? ConfigModel.Z88DK_CLIB_NEW
            : ConfigModel.Z88DK_CLIB_DEFAULT;
    }

    /**
     * Fuentes de apoyo que hay que compilar junto al proyecto porque la libreria
     * de C del toolchain va incompleta.
     *
     * Para CPC, la copia integrada de cpc_clib.lib no trae el modulo
     * fcntl/writebyte.c que usa stdio/fputc_callee.c, de modo que cualquier
     * llamada a printf deja el enlace con "undefined symbol: writebyte". El propio
     * z88dk incluye ese fuente en libsrc/target/cpc/fcntl/writebyte.c y
     * compilarlo junto al proyecto lo resuelve. No hay riesgo de simbolo
     * duplicado: el enlazador solo extrae un miembro del archivo si el simbolo
     * sigue sin definir cuando llega a el.
     *
     * Si el fuente no esta disponible se omite y el build fallara con el error
     * original de la libreria.
     */
    private List<String> z88dkSupportSources(String z88dkProfile, String compilerExecutable) {
        if (!Z88DK_PROFILE_CPC.equals(buildArtifactService.normalizeZ88dkProfile(z88dkProfile))) return List.of();
        return toolchains.findToolchainFile(compilerExecutable, Z88DK_CPC_SUPPORT_SOURCE)
            .map(support -> List.of(support.getAbsolutePath()))
            .orElse(List.of());
    }

    // ---- gcc ----

    private CompilePlan planGcc(File file, File projectRootDir, File outputDir, File workingDirectory,
                                ConfigModel configModel) {
        String gccBin = configModel.getConfigProperty("gcc_bin", "");
        String compiler;
        if (gccBin == null || gccBin.isBlank()) {
            if (!toolchains.isCommandAvailable("gcc")) {
                return new CompilePlan.Failed(BuildProblem.GCC_NOT_FOUND, "");
            }
            compiler = "gcc";
        } else {
            compiler = toolchains.compilerExecutable(gccBin, "gcc");
        }

        String outputBaseName = outputBaseName(file.getName());
        String nativeOutputName = toolchains.isWindows() ? outputBaseName + ".exe" : outputBaseName;
        File outputFile = new File(outputDir, nativeOutputName);
        List<File> gccSources = nativeGccBuildService.collectNativeSources(projectRootDir, outputDir, file);
        NativeGccBuildService.GccBuildPlan plan = nativeGccBuildService.buildPlan(
            compiler,
            configModel.getConfigProperty("gcc_opt_level", "none"),
            configModel.getConfigProperty("gcc_defines", ""),
            configModel.getConfigProperty("gcc_includes", ""),
            configModel.getConfigProperty("gcc_extra_args", ""),
            outputFile,
            gccSources
        );

        List<List<String>> commands = new ArrayList<>();
        List<File> changedSources = new ArrayList<>();
        for (NativeGccBuildService.GccCompileStep step : plan.compileSteps()) {
            changedSources.add(step.source());
            commands.add(step.command());
        }
        commands.add(plan.linkStep().command());

        return new CompilePlan.Ready(
            commands,
            workingDirectory,
            outputDir,
            Optional.of(new CompilePlan.NativeBuild(compiler, outputFile, changedSources))
        );
    }

    // ---- cc65 ----

    private CompilePlan planCc65(BuildUnit unit, File outputDir, File workingDirectory, ConfigModel configModel) {
        String cc65Bin = configModel.getConfigProperty("cc65_bin", "");
        String cl65;
        if (cc65Bin != null && !cc65Bin.isBlank()) {
            cl65 = toolchains.compilerExecutable(cc65Bin, "cl65");
        } else {
            Optional<File> bundledCc65 = toolchains.bundledCc65Bin();
            if (bundledCc65.isEmpty()) {
                return new CompilePlan.Failed(BuildProblem.CC65_NOT_FOUND, "");
            }
            cl65 = toolchains.compilerExecutable(bundledCc65.get().getAbsolutePath(), "cl65");
        }

        String cc65Target = buildArtifactService.normalizeCc65Target(
            configModel.getConfigProperty("cc65_target", CC65_TARGET_ATARI));
        boolean atariAssembly = CC65_TARGET_ATARI.equals(cc65Target) && unit.allAssembly();
        String outputArtifact = new File(
            outputDir,
            unit.baseName() + buildArtifactService.cc65ArtifactExtension(cc65Target)
        ).getAbsolutePath();

        List<String> cmd = new ArrayList<>();
        cmd.add(cl65);
        if (atariAssembly) {
            Optional<File> asmConfig = toolchains.cc65AtariAsmConfig(cl65);
            if (asmConfig.isEmpty()) {
                return new CompilePlan.Failed(BuildProblem.CC65_ATARI_ASM_CONFIG_MISSING, "");
            }
            cmd.add("-t");
            cmd.add("none");
            cmd.add("-C");
            cmd.add(asmConfig.get().getAbsolutePath());

            toolchains.cc65AsmIncludeDir(cl65).ifPresent(asmIncludeDir -> {
                cmd.add("-I");
                cmd.add(asmIncludeDir.getAbsolutePath());
            });
        } else {
            cmd.addAll(buildArtifactService.cc65TargetArguments(cc65Target));
            String optLevel = configModel.getConfigProperty("cc65_opt_level", "none");
            if (!optLevel.equals("none")) {
                cmd.add(optLevel);
            }
        }
        compilerArgs.addMacroFlags(cmd, configModel.getConfigProperty("cc65_defines", ""));
        compilerArgs.addIncludeFlags(cmd, configModel.getConfigProperty("cc65_includes", ""));
        compilerArgs.addExtraArgs(cmd, configModel.getConfigProperty("cc65_extra_args", ""));
        cmd.add("-o");
        cmd.add(outputArtifact);
        cmd.addAll(unit.paths());

        return single(cmd, workingDirectory, outputDir);
    }

    // ---- GBDK ----

    private CompilePlan planGbdk(BuildUnit unit, File outputDir, File workingDirectory, ConfigModel configModel,
                                 boolean debug) {
        Optional<File> gbdkBinDir = toolchains.bundledGbdkBin();
        if (gbdkBinDir.isEmpty()) {
            return new CompilePlan.Failed(BuildProblem.GBDK_NOT_FOUND, "");
        }

        String compiler = toolchains.compilerExecutable(gbdkBinDir.get().getAbsolutePath(), "lcc");
        boolean gbdkAssembly = unit.allAssembly();
        // Opciones al estilo de lcc: las usa lcc tal cual o el driver de Samaruc las reparte.
        List<String> cmd = new ArrayList<>();

        // Las opciones de optimizacion son para el compilador C: lcc no las
        // acepta cuando el fuente es ensamblador (SM83 / sdasgb).
        if (!gbdkAssembly) {
            String gbdkOptLevel = configModel.getConfigProperty("gbdk_opt_level", "none");
            if (gbdkOptLevel != null && !gbdkOptLevel.equalsIgnoreCase("none") && !gbdkOptLevel.isBlank()) {
                cmd.add(gbdkOptLevel);
            }
            // lcc no conoce --opt-code-*: sin -Wf las pasaba al enlazador (sdldgb), que las
            // tomaba por un fichero de comandos y se quedaba esperando entrada. -Wf las lleva a sdcc.
            if (Boolean.parseBoolean(configModel.getConfigProperty("gbdk_opt_speed", "false"))) {
                cmd.add("-Wf--opt-code-speed");
            }
            if (Boolean.parseBoolean(configModel.getConfigProperty("gbdk_opt_size", "false"))) {
                cmd.add("-Wf--opt-code-size");
            }
        }

        compilerArgs.addMacroFlags(cmd, configModel.getConfigProperty("gbdk_defines", ""));
        compilerArgs.addIncludeFlags(cmd, configModel.getConfigProperty("gbdk_includes", ""));
        compilerArgs.addExtraArgs(cmd, configModel.getConfigProperty("gbdk_extra_args", ""));
        if (debug && !cmd.contains("-debug")) {
            cmd.add("-debug");
        }

        File rom = new File(outputDir, unit.baseName() + ".gb");
        if (!GBDK_DRIVER_LCC.equalsIgnoreCase(configModel.getConfigProperty(GBDK_DRIVER_KEY, GBDK_DRIVER_SAMARUC))) {
            Optional<GbdkOptions> options = GbdkOptions.parse(cmd);
            if (options.isPresent()) {
                // Mismos pasos que lcc, sin lcc. Si una opción no se sabe traducir, se usa lcc.
                File gbdkRoot = gbdkBinDir.get().getAbsoluteFile().getParentFile();
                GbdkBuildPlanner planner = new GbdkBuildPlanner(gbdkRoot, GbdkPlatform.gameBoy(), toolchains.isWindows());
                List<List<String>> commands;
                File objDir;
                if (unit.project().isPresent()) {
                    // Proyecto: solo se recompilan los fuentes que cambiaron (o si cambió alguna
                    // cabecera). Los objetos van en una carpeta por combinación de opciones, para
                    // no enlazar objetos compilados con otras.
                    objDir = new File(new File(outputDir, "obj"), optionsStamp(options.get()));
                    long headers = unit.project().get().newestHeaderModified();
                    commands = planner.plan(unit.sources(), rom, objDir, options.get(),
                        so -> !so.isUpToDate(headers));
                } else {
                    objDir = new File(outputDir, "obj");
                    commands = planner.plan(unit.primary(), rom, objDir, options.get());
                }
                File map = new File(outputDir, unit.baseName() + ".map");
                return new CompilePlan.Ready(commands, workingDirectory, outputDir, Optional.empty(), List.of(objDir),
                    Optional.of(new CompilePlan.MemoryMap(CompilePlan.MapFormat.GAME_BOY, map, rom)));
            }
        }

        cmd.add(0, compiler);
        cmd.add("-o");
        cmd.add(rom.getAbsolutePath());
        cmd.addAll(unit.paths());

        return single(cmd, workingDirectory, outputDir);
    }

    /** Huella corta de las opciones que afectan a los objetos. */
    private static String optionsStamp(GbdkOptions options) {
        int hash = java.util.Objects.hash(options.compilerOptions(), options.assemblerOptions());
        return String.format("%08x", hash);
    }

    // ---- utilidades ----

    private static CompilePlan.Ready single(List<String> cmd, File workingDirectory, File outputDir) {
        return new CompilePlan.Ready(List.of(cmd), workingDirectory, outputDir, Optional.empty());
    }

    private static String outputBaseName(String sourceFileName) {
        int dotIndex = sourceFileName.lastIndexOf('.');
        return dotIndex >= 0 ? sourceFileName.substring(0, dotIndex) : sourceFileName;
    }
}
