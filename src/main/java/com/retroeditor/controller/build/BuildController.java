package com.retroeditor.controller.build;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

import com.retroeditor.controller.terminal.TerminalController;
import com.retroeditor.emulator.EmulatorLauncher;
import com.retroeditor.model.ConfigModel;
import com.retroeditor.service.UserActionMonitor;
import com.retroeditor.service.build.memory.MemoryReport;
import com.retroeditor.service.build.memory.MemoryReportService;
import com.retroeditor.service.build.BuildArtifactService;
import com.retroeditor.service.build.CompileCommandService;
import com.retroeditor.service.build.CompilePlan;
import com.retroeditor.service.build.CompilationRunner;
import com.retroeditor.service.build.BuildProblem;
import com.retroeditor.service.build.MakeBuildService;
import com.retroeditor.service.build.BasicBuildService;
import com.retroeditor.service.build.CpcDiskImageService;
import com.retroeditor.service.build.RunTargetService;
import com.retroeditor.service.build.ToolchainLocator;
import com.retroeditor.service.basic.BasicDialect;
import com.retroeditor.service.basic.BasicDialectResolver;
import com.retroeditor.util.FXUtils;

import javafx.event.ActionEvent;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import org.fxmisc.richtext.StyleClassedTextArea;

public class BuildController {

    private static final String COMPILER_GBDK = "GBDK";
    private static final String COMPILER_Z88DK = "z88dk";
    private static final String COMPILER_CC65 = "cc65";
    private static final String LEGACY_SPECTRUM = "Spectrum";
    private static final String Z88DK_PROFILE_SPECTRUM = "spectrum";
    private static final String CC65_TARGET_ATARI   = "atari";
    private static final String EMULATOR_EMULICIOUS = RunTargetService.Emulator.EMULICIOUS.configName();
    private static final String EMULATOR_CAP32      = RunTargetService.Emulator.CAP32.configName();
    private static final String EMULATOR_OPENMSX    = RunTargetService.Emulator.OPENMSX.configName();
    private static final String EMULATOR_MESEN      = RunTargetService.Emulator.MESEN.configName();

    FXUtils            fxUtils            = new FXUtils();
    TerminalController terminalController = new TerminalController();
    private TerminalController embeddedTerminalController;
    private final BuildArtifactService buildArtifactService = new BuildArtifactService();
    private final CpcDiskImageService cpcDiskImageService = new CpcDiskImageService();
    private final ToolchainLocator toolchains = new ToolchainLocator();
    private final CompileCommandService compileCommandService = new CompileCommandService(toolchains);
    private final MemoryReportService memoryReportService = new MemoryReportService();
    private final CompilationRunner compilationRunner = new CompilationRunner();
    private final MakeBuildService makeBuildService = new MakeBuildService(toolchains, compileCommandService);
    private final BasicBuildService basicBuildService = new BasicBuildService(compileCommandService);
    private final RunTargetService runTargets = new RunTargetService(buildArtifactService, compileCommandService, cpcDiskImageService);
    private final BooleanProperty compilationRunning = new SimpleBooleanProperty(false);
    private ResourceBundle bundle;

    /** Actualiza el bundle de idioma usado en los mensajes de la UI. */
    public void setBundle(ResourceBundle bundle) {
        this.bundle = bundle;
    }

    private String msg(String key, String fallback) {
        if (bundle == null) return fallback;
        try {
            return bundle.getString(key);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String msgFmt(String key, String fallback, Object... args) {
        String pattern = msg(key, fallback);
        try {
            return java.text.MessageFormat.format(pattern, args);
        } catch (Exception ignored) {
            return pattern;
        }
    }

    /**
     * Conecta el controlador de la terminal embebida (ConPTY/PTY) para poder lanzar
     * programas de consola compilados en C dentro del terminal real.
     */
    public void setEmbeddedTerminalController(TerminalController controller) {
        this.embeddedTerminalController = controller;
    }

    /**
     * Compila el archivo actualmente abierto en la pestaña seleccionada.
     * @param event
     * @param consoleOutputArea
     * @param tabPane
     * @param tabFileMap
     * @param configModel
     */
    public void onCompilar(ActionEvent event,
                          StyleClassedTextArea consoleOutputArea,
                          TabPane tabPane,
                          Map<Tab, File> tabFileMap,
                          ConfigModel configModel,
                          File projectRootDir,
                          CompilationListener compilerOutputListener) {
        compileCurrentFile(consoleOutputArea, tabPane, tabFileMap, configModel, projectRootDir, compilerOutputListener, null, false);
    }

    /**
     * Compila el fichero activo con información de depuración (GBDK {@code -debug}) y, si
     * termina bien, entrega la ROM de Game Boy a {@code onRomReady} en el hilo de JavaFX; si no,
     * llama a {@code onFailure} (también si la compilación no llega a lanzarse).
     * Solo GBDK genera el {@code .cdb} que entiende Emulicious; con otro compilador avisa y falla.
     */
    public void compileForDebug(StyleClassedTextArea consoleOutputArea,
                                TabPane tabPane,
                                Map<Tab, File> tabFileMap,
                                ConfigModel configModel,
                                File projectRootDir,
                                CompilationListener compilerOutputListener,
                                java.util.function.Consumer<File> onRomReady,
                                Runnable onFailure) {
        String selectedCompiler = configModel.getConfigProperty("compilador_seleccionado", COMPILER_GBDK);
        File file = getCurrentFile(tabPane, tabFileMap);
        if (!COMPILER_GBDK.equalsIgnoreCase(selectedCompiler) || isCompilationRunning() || file == null) {
            terminalController.appendConsoleOutput(!COMPILER_GBDK.equalsIgnoreCase(selectedCompiler)
                ? msg("debug.onlyGbdk", "El depurador de momento solo funciona con Game Boy (GBDK) en Emulicious.")
                : msg("build.run.noFile", "No hay archivo abierto para ejecutar."), consoleOutputArea);
            onFailure.run();
            return;
        }
        java.util.concurrent.atomic.AtomicBoolean finished = new java.util.concurrent.atomic.AtomicBoolean();
        compileCurrentFile(consoleOutputArea, tabPane, tabFileMap, configModel, projectRootDir, compilerOutputListener,
            exitCode -> {
                finished.set(true);
                RunTargetService.Resolution resolution = exitCode == 0
                    ? runTargets.resolveArtifact(RunTargetService.Platform.GAMEBOY, file, projectRootDir, null)
                    : null;
                Platform.runLater(() -> {
                    if (resolution instanceof RunTargetService.Found found) {
                        onRomReady.accept(found.target().artifact());
                        return;
                    }
                    if (exitCode == 0) {
                        terminalController.appendConsoleOutput(
                            msg("debug.romMissing", "No se encontró la ROM compilada para depurar."), consoleOutputArea);
                    }
                    onFailure.run();
                });
            }, true);
        // Las comprobaciones previas (fichero no compilable, sin toolchain...) salen sin compilar.
        if (!finished.get() && !isCompilationRunning()) {
            onFailure.run();
        }
    }

    /** Emulicious.jar incluido, si está. */
    public java.util.Optional<File> bundledEmulicious() {
        return toolchains.bundledEmulatorJar("Emulicious");
    }

    /**
     * Compila el archivo de la pestaña activa. {@code onFinish} recibe el código de salida
     * cuando termina la compilación de un fuente C/ensamblador (no se usa con Makefile ni BASIC).
     */
    private void compileCurrentFile(StyleClassedTextArea consoleOutputArea,
                                    TabPane tabPane,
                                    Map<Tab, File> tabFileMap,
                                    ConfigModel configModel,
                                    File projectRootDir,
                                    CompilationListener compilerOutputListener,
                                    IntConsumer onFinish,
                                    boolean debug) {

        if (isCompilationRunning()) {
            terminalController.appendConsoleOutput(msg("build.compile.alreadyRunning", "Ya hay una compilación en curso. Espera a que termine antes de iniciar otra."), consoleOutputArea);
            return;
        }

        String selectedCompiler = configModel.getConfigProperty("compilador_seleccionado", COMPILER_GBDK);

        File selectedFile = getCurrentFile(tabPane, tabFileMap);
        if (selectedFile != null && BasicDialectResolver.isBasicFile(selectedFile)) {
            BasicDialect dialect = resolveBasicDialectForExecution(selectedFile, projectRootDir, null);
            if (dialect == BasicDialect.ATARI) {
                compileAtariBasic(selectedFile, projectRootDir, consoleOutputArea, configModel);
                return;
            }
            if (dialect == BasicDialect.ZX) {
                compileZxBasic(selectedFile, projectRootDir, consoleOutputArea);
                return;
            }
            if (dialect != null && dialect.isConcrete()) {
                terminalController.appendConsoleOutput(
                        msgFmt("build.basic.unsupported", "La integración de {0} aún no está disponible en Samaruc.", basicDialectLabel(dialect)), consoleOutputArea);
                return;
            }
            terminalController.appendConsoleOutput(
                    msgFmt("build.basic.dialectNotSet", "El dialecto BASIC de ''{0}'' no está fijado. Usa ''Herramientas > Dialecto BASIC...'' para elegirlo.", selectedFile.getName()),
                    consoleOutputArea);
            return;
        }
        if (shouldUseMakeBuild(selectedCompiler, selectedFile, projectRootDir)) {
            runMakeTarget(
                selectedFile,
                projectRootDir,
                configModel,
                selectedCompiler,
                configModel.getConfigProperty("make_build_target", ""),
                "COMPILE",
                consoleOutputArea,
                compilerOutputListener
            );
            return;
        }

        Tab tab = fxUtils.getSelectedTab(tabPane);

        if (tab == null) {
            UserActionMonitor.errorOccurred("COMPILE", "Sin archivo abierto");
            terminalController.appendConsoleOutput(msg("build.compile.noFile", "No hay archivo abierto para compilar."),consoleOutputArea);
            return;
        }

        File file = tabFileMap.get(tab);

        if (file == null) {
            UserActionMonitor.errorOccurred("COMPILE", "Archivo no guardado");
            terminalController.appendConsoleOutput(msg("build.compile.unsaved", "No se puede compilar: el archivo no está guardado."),consoleOutputArea);
            return;
        }

        UserActionMonitor.compilationStarted(selectedCompiler, file.getName());

        File outputDir = compileCommandService.outputDirectory(file, projectRootDir);
        if (!ensureOutputDirectory(outputDir, consoleOutputArea)) {
            return;
        }

        CompilePlan plan = compileCommandService.plan(file, projectRootDir, configModel, selectedCompiler, debug);
        if (plan instanceof CompilePlan.Failed failed) {
            reportCompileProblem(failed, consoleOutputArea);
            return;
        }

        CompilePlan.Ready ready = (CompilePlan.Ready) plan;
        for (File directory : ready.extraDirectories()) {
            if (!ensureOutputDirectory(directory, consoleOutputArea)) return;
        }
        logCompilePlan(ready, consoleOutputArea);

        List<String[]> commands = new ArrayList<>();
        for (List<String> command : ready.commands()) {
            commands.add(command.toArray(new String[0]));
        }
        startCompilationStepsInBackground(
            file,
            commands,
            ready.workingDirectory(),
            selectedCompiler,
            configModel,
            consoleOutputArea,
            compilerOutputListener,
            null,
            exitCode -> {
                if (exitCode == 0) {
                    ready.memoryMap().ifPresent(map -> reportMemoryUsage(map, consoleOutputArea));
                }
                if (onFinish != null) {
                    onFinish.accept(exitCode);
                }
            }
        );
    }

    /** Ocupación por banco/región a partir del mapa del enlazador, con aviso si alguna pasa del 90 %. */
    private void reportMemoryUsage(CompilePlan.MemoryMap map, StyleClassedTextArea consoleOutputArea) {
        memoryReportService.read(map).ifPresent(report -> {
            terminalController.appendConsoleOutput(
                msgFmt("build.memory.header", "Uso de memoria de {0}:", map.image().getName()), consoleOutputArea);
            for (String line : report.lines()) {
                terminalController.appendConsoleOutput("  " + line, consoleOutputArea);
            }
            for (MemoryReport.Region region : report.nearlyFull()) {
                terminalController.appendConsoleOutput(
                    msgFmt("build.memory.nearlyFull", "Aviso: {0} está al {1} % de su capacidad.",
                        region.name(), String.valueOf(Math.round(region.fraction() * 100))),
                    consoleOutputArea);
            }
        });
    }

    /** Escribe en la consola qué se va a compilar y dónde, igual que antes de extraer el servicio. */
    private void logCompilePlan(CompilePlan.Ready ready, StyleClassedTextArea consoleOutputArea) {
        File workingDirectory = ready.workingDirectory();
        File outputDir = ready.outputDirectory();

        if (ready.nativeBuild().isPresent()) {
            CompilePlan.NativeBuild nativeBuild = ready.nativeBuild().get();
            terminalController.appendConsoleOutput(msgFmt("build.compile.with", "Compilando con: {0}", nativeBuild.compiler()), consoleOutputArea);
            if (workingDirectory != null) {
                terminalController.appendConsoleOutput(msgFmt("build.compile.workingDir", "Directorio de compilación: {0}", workingDirectory.getAbsolutePath()), consoleOutputArea);
            }
            terminalController.appendConsoleOutput(msgFmt("build.compile.outputDir", "Salida de compilación: {0}", outputDir.getAbsolutePath()), consoleOutputArea);
            terminalController.appendConsoleOutput(msgFmt("build.compile.binary", "Salida del binario: {0}", nativeBuild.outputFile().getAbsolutePath()), consoleOutputArea);

            if (nativeBuild.changedSources().isEmpty()) {
                terminalController.appendConsoleOutput(msg("build.compile.upToDate", "Nada que recompilar: todos los .o están actualizados."), consoleOutputArea);
            }
            for (File source : nativeBuild.changedSources()) {
                terminalController.appendConsoleOutput(msgFmt("build.compile.source", "Compilando: {0}", source.getName()), consoleOutputArea);
            }
            terminalController.appendConsoleOutput(msgFmt("build.compile.linking", "Enlazando: {0}", nativeBuild.outputFile().getName()), consoleOutputArea);
            return;
        }

        terminalController.appendConsoleOutput(msgFmt("build.compile.with", "Compilando con: {0}", CompileCommandService.formatCommandForDisplay(ready.commands().get(0))), consoleOutputArea);
        if (workingDirectory != null) {
            terminalController.appendConsoleOutput(msgFmt("build.compile.workingDir", "Directorio de compilación: {0}", workingDirectory.getAbsolutePath()), consoleOutputArea);
        }
        terminalController.appendConsoleOutput(msgFmt("build.compile.outputDir", "Salida de compilación: {0}", outputDir.getAbsolutePath()), consoleOutputArea);
    }

    /** Muestra el aviso y la línea de consola de cada motivo por el que no se puede compilar. */
    private void reportCompileProblem(CompilePlan.Failed failed, StyleClassedTextArea consoleOutputArea) {
        String header;
        String content;
        String consoleLine;
        switch (failed.problem()) {
            case Z88DK_NOT_CONFIGURED -> {
                String profileLabel = failed.detail();
                header = msgFmt("build.problem.z88dk.header", "No se ha configurado la ruta de Z88DK para {0}", profileLabel);
                content = msgFmt("build.problem.z88dk.content", "No se ha configurado la ruta del bin de Z88DK para {0} y no se encuentra la copia integrada en libs/devkits/z88dk.", profileLabel);
                consoleLine = msgFmt("build.problem.z88dk.console", "ERROR: No se ha configurado la ruta del bin de Z88DK para {0}.", profileLabel);
            }
            case GCC_NOT_FOUND -> {
                header = msg("build.problem.gcc.header", "No se encontró el compilador GCC");
                content = msg("build.problem.gcc.content", "GCC no está disponible en el PATH. Configura la ruta del bin de GCC en las opciones de configuración.");
                consoleLine = msg("build.problem.gcc.console", "ERROR: No se encontró GCC. Configura la ruta del bin de GCC o añádelo al PATH.");
            }
            case CC65_NOT_FOUND -> {
                header = msg("build.problem.cc65.header", "No se encontró CC65 integrado");
                content = msg("build.problem.cc65.content", "No se ha encontrado la distribución de CC65 incluida con Samaruc en la carpeta libs/devkits/cc65/bin.");
                consoleLine = msg("build.problem.cc65.console", "ERROR: No se encontró la distribución de CC65 integrada en libs/devkits/cc65/bin.");
            }
            case CC65_ATARI_ASM_CONFIG_MISSING -> {
                header = msg("build.problem.atariAsm.header", "No se encontró la configuración de Atari ASM");
                content = msg("build.problem.atariAsm.content", "No se ha encontrado atari-asm-xex.cfg en la distribución de CC65. Se esperaba en <cc65>/cfg/atari-asm-xex.cfg.");
                consoleLine = msg("build.problem.atariAsm.console", "ERROR: No se encontró <cc65>/cfg/atari-asm-xex.cfg para compilar ensamblador de Atari.");
            }
            case GBDK_NOT_FOUND -> {
                header = msg("build.problem.gbdk.header", "No se encontró GBDK integrado");
                content = msg("build.problem.gbdk.content", "No se ha encontrado la distribución de GBDK incluida con Samaruc en la carpeta libs/devkits/gbdk/bin.");
                consoleLine = msg("build.problem.gbdk.console", "ERROR: No se encontró la distribución de GBDK integrada en libs/devkits/gbdk/bin.");
            }
            default -> throw new IllegalStateException("Problema de compilación sin mensaje: " + failed.problem());
        }

        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle(msg("build.problem.title", "Error de compilación"));
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();

        terminalController.appendConsoleOutput(consoleLine, consoleOutputArea);
    }

    public boolean isCompilationRunning() {
        return compilationRunning.get();
    }

    public ReadOnlyBooleanProperty compilationRunningProperty() {
        return compilationRunning;
    }

    public void cancelActiveCompilation(StyleClassedTextArea consoleOutputArea) {
        if (!isCompilationRunning()) {
            terminalController.appendConsoleOutput(msg("build.cancel.none", "No hay ninguna compilación activa para cancelar."), consoleOutputArea);
            return;
        }

        terminalController.appendConsoleOutput(msg("build.cancel.running", "Cancelando compilación en curso..."), consoleOutputArea);
        stopActiveCompilation();
    }

    public void stopActiveCompilation() {
        compilationRunner.cancel();
    }

    private void startCompilationInBackground(File file,
                                              String[] cmd,
                                              File workingDirectory,
                                              String selectedCompiler,
                                              ConfigModel configModel,
                                              StyleClassedTextArea consoleOutputArea,
                                              CompilationListener compilerOutputListener,
                                              Map<String, String> extraEnvironment,
                                              IntConsumer onFinish) {
        startCompilationStepsInBackground(
            file,
            List.<String[]>of(cmd),
            workingDirectory,
            selectedCompiler,
            configModel,
            consoleOutputArea,
            compilerOutputListener,
            extraEnvironment,
            onFinish
        );
    }

    private void startCompilationStepsInBackground(File file,
                                                   List<String[]> commands,
                                                   File workingDirectory,
                                                   String selectedCompiler,
                                                   ConfigModel configModel,
                                                   StyleClassedTextArea consoleOutputArea,
                                                   CompilationListener compilerOutputListener,
                                                   Map<String, String> extraEnvironment,
                                                   IntConsumer onFinish) {
        updateCompilationRunning(true);

        final File buildSubject = file != null ? file : new File("build");

        List<List<String>> jobCommands = new ArrayList<>();
        for (String[] command : commands) {
            jobCommands.add(Arrays.asList(command));
        }
        CompilationRunner.Job job = new CompilationRunner.Job(
            jobCommands,
            workingDirectory,
            toolchains.compilerPathPrepend(selectedCompiler, configModel),
            extraEnvironment
        );

        compilationRunner.start(job, "compiler-" + buildSubject.getName(), new CompilationRunner.Listener() {
            private boolean missingMainHintShown;

            @Override
            public void onLine(String line) {
                terminalController.appendConsoleOutput(line, consoleOutputArea);
                if (!missingMainHintShown && line.contains("undefined symbol: _main")) {
                    terminalController.appendConsoleOutput(
                        msg("build.compile.missingMain", "Pista: no se detecta la función main en el .c compilado. Revisa que el archivo no esté vacío y que defina 'void main(void)' o 'int main(void)'."),
                        consoleOutputArea
                    );
                    missingMainHintShown = true;
                }
                if (compilerOutputListener != null) {
                    compilerOutputListener.onOutputLine(buildSubject, line);
                }
            }

            @Override
            public void onFinished(int exitCode) {
                terminalController.appendConsoleOutput(
                    msgFmt("build.compile.finished", "Compilación finalizada. Código de salida: {0}", String.valueOf(exitCode)), consoleOutputArea);
                if (compilerOutputListener != null) {
                    compilerOutputListener.onFinished(buildSubject, exitCode);
                }
                UserActionMonitor.compilationFinished(exitCode, buildSubject.getName());
                if (onFinish != null) {
                    onFinish.accept(exitCode);
                }
            }

            @Override
            public void onInterrupted() {
                terminalController.appendConsoleOutput(msg("build.compile.interrupted", "Compilación interrumpida."), consoleOutputArea);
                UserActionMonitor.compilationError("Compilación interrumpida");
            }

            @Override
            public void onFailed(Exception error) {
                UserActionMonitor.compilationError(error.getMessage());
                terminalController.appendConsoleOutput(msgFmt("build.compile.failed", "Error al ejecutar el compilador: {0}", error.getMessage()), consoleOutputArea);
            }

            @Override
            public void onCompleted() {
                updateCompilationRunning(false);
            }
        });
    }

    /** Carpetas que se anteponen al PATH del compilador para que encuentre sus herramientas. */
    private void updateCompilationRunning(boolean running) {
        if (Platform.isFxApplicationThread()) {
            compilationRunning.set(running);
        } else {
            Platform.runLater(() -> compilationRunning.set(running));
        }
    }

    /**
     * Ejecuta el archivo compilado en el emulador correspondiente.
     * @param event
     * @param consoleOutputArea
     * @param tabPane
     * @param tabFileMap
     * @param configModel
     */
    public  void onEjecutar( ActionEvent event,
                             StyleClassedTextArea consoleOutputArea,
                             TabPane tabPane,
                             Map<Tab, File> tabFileMap,
                             ConfigModel configModel,
                             File projectRootDir,
                             Stage ownerStage) {

        String selectedCompiler = configModel.getConfigProperty("compilador_seleccionado", COMPILER_GBDK);
        File selectedFile = getCurrentFile(tabPane, tabFileMap);

        if (selectedFile != null && BasicDialectResolver.isBasicFile(selectedFile)) {
            BasicDialect dialect = resolveBasicDialectForExecution(selectedFile, projectRootDir, ownerStage);
            if (dialect == BasicDialect.ATARI) {
                runAtariBasic(selectedFile, projectRootDir, consoleOutputArea, ownerStage, configModel);
                return;
            }
            if (dialect == BasicDialect.ZX) {
                runZxBasic(selectedFile, projectRootDir, consoleOutputArea, ownerStage);
                return;
            }
            if (dialect != null && dialect.isConcrete()) {
                terminalController.appendConsoleOutput(
                        msgFmt("build.basic.unsupported", "La integración de {0} aún no está disponible en Samaruc.", basicDialectLabel(dialect)), consoleOutputArea);
                return;
            }
            terminalController.appendConsoleOutput(
                    msgFmt("build.basic.dialectNotSet", "El dialecto BASIC de ''{0}'' no está fijado. Usa ''Herramientas > Dialecto BASIC...'' para elegirlo.", selectedFile.getName()),
                    consoleOutputArea);
            return;
        }

        terminalController.appendConsoleOutput(msg("build.run.compiling", "Compilando y ejecutando..."), consoleOutputArea);

        if (shouldUseMakeBuild(selectedCompiler, selectedFile, projectRootDir)) {
            runMakeTarget(
                selectedFile,
                projectRootDir,
                configModel,
                selectedCompiler,
                configModel.getConfigProperty("make_run_target", "run"),
                "EXECUTION",
                consoleOutputArea,
                null
            );
            return;
        }

        File file = selectedFile;

        if (file == null) {
            UserActionMonitor.errorOccurred("EXECUTION", "Sin archivo para ejecutar");
            terminalController.appendConsoleOutput(msg("build.run.noFile", "No hay archivo abierto para ejecutar."), consoleOutputArea);
            return;
        }

        String selectedProfile = buildArtifactService.normalizeZ88dkProfile(configModel.getConfigProperty("z88dk_profile", Z88DK_PROFILE_SPECTRUM));
        String selectedCc65Target = configModel.getConfigProperty("cc65_target", CC65_TARGET_ATARI);
        String selectedEmulator = ConfigModel.normalizeEmulatorSelection(configModel.getConfigProperty(
            "emulador_seleccionado",
            runTargets.defaultEmulator(selectedCompiler, selectedProfile, selectedCc65Target).configName()
        ));

        // F6/Play compila primero y, si termina OK, lanza el emulador o el ejecutable nativo.
        compileCurrentFile(
            consoleOutputArea,
            tabPane,
            tabFileMap,
            configModel,
            projectRootDir,
            null,
            exitCode -> {
                if (exitCode != 0) return;
                if (isGccCompiler(selectedCompiler)) {
                    Platform.runLater(() -> runNativeExecutable(
                        file,
                        projectRootDir,
                        consoleOutputArea,
                        configModel.getConfigProperty("terminal_shell", "auto")
                    ));
                } else {
                    Platform.runLater(() -> launchWithEmulator(selectedEmulator, file, projectRootDir, consoleOutputArea, ownerStage, configModel));
                }
            },
            false
        );
    }

    /**
     * Resuelve el dialecto BASIC de un fichero {@code .bas} para compilar/ejecutar.
     * Cuando no hay señal (GENERIC), pregunta al usuario (solo si hay ventana
     * propietaria) y persiste la elección en el sidecar del proyecto si existe;
     * en un {@code .bas} suelto la recuerda para la sesión.
     *
     * @return dialecto a usar, o {@code null} si queda GENERIC sin fijar.
     */
    private BasicDialect resolveBasicDialectForExecution(File sourceFile, File projectRootDir, Stage ownerStage) {
        BasicDialect dialect = basicBuildService.resolveDialect(sourceFile, projectRootDir);
        if (dialect != BasicDialect.GENERIC) return dialect;

        if (ownerStage == null) return null;
        BasicDialect chosen = askBasicDialectChoice(ownerStage);
        if (chosen == null || !chosen.isConcrete()) return null;

        basicBuildService.rememberDialect(sourceFile, projectRootDir, chosen);
        return chosen;
    }

    private BasicDialect askBasicDialectChoice(Stage ownerStage) {
        BasicDialect[] options = {
            BasicDialect.ATARI, BasicDialect.ZX, BasicDialect.CPC,
            BasicDialect.C64, BasicDialect.MSX, BasicDialect.GENERIC
        };
        java.util.LinkedHashMap<String, BasicDialect> byLabel = new java.util.LinkedHashMap<>();
        for (BasicDialect option : options) {
            byLabel.put(basicDialectLabel(option), option);
        }
        ChoiceDialog<String> dialog = new ChoiceDialog<>(null, new ArrayList<>(byLabel.keySet()));
        if (ownerStage != null) dialog.initOwner(ownerStage);
        dialog.setTitle(msg("basic.dialect.title", "Dialecto BASIC"));
        dialog.setHeaderText(msg("basic.dialect.header", "¿Qué dialecto BASIC es este archivo?"));
        return dialog.showAndWait().map(byLabel::get).orElse(null);
    }

    private String basicDialectLabel(BasicDialect dialect) {
        return msg("basic.dialect." + dialect.name().toLowerCase(Locale.ROOT), dialect.getDefaultLabel());
    }

    /**
     * Flujo "Ejecutar" de un proyecto Atari BASIC: tokeniza la fuente, escribe
     * la imagen BASIC ({@code .bas}) en la carpeta de salida y abre Altirra con
     * ella. Altirra carga y ejecuta el programa directamente; no se necesita un
     * ATR bootable ni un DOS.
     */
    private void runAtariBasic(File sourceFile,
                               File projectRootDir,
                               StyleClassedTextArea consoleOutputArea,
                               Stage ownerStage,
                               ConfigModel configModel) {
        File basFile = buildAtariBasicProgram(sourceFile, projectRootDir, consoleOutputArea, configModel);
        if (basFile == null) {
            return;
        }
        launchAltirraRom(basFile, consoleOutputArea, ownerStage, configModel);
    }

    /**
     * Flujo "Compilar" de un proyecto Atari BASIC: valida la sintaxis y deja la
     * imagen ATR y el ejecutable XEX en la carpeta de salida, sin lanzar el
     * emulador.
     */
    private void compileAtariBasic(File sourceFile,
                                   File projectRootDir,
                                   StyleClassedTextArea consoleOutputArea,
                                   ConfigModel configModel) {
        if (buildAtariBasicAtr(sourceFile, projectRootDir, consoleOutputArea, configModel) != null) {
            buildAtariBasicXex(sourceFile, projectRootDir, consoleOutputArea, configModel);
        }
    }

    /**
     * Tokeniza la fuente Atari BASIC y escribe la imagen BASIC ({@code .bas}) en
     * la carpeta de salida. Devuelve el fichero generado, o {@code null} si hubo
     * un error que ya se habra reportado por consola/UI.
     */
    private File buildAtariBasicProgram(File sourceFile,
                                        File projectRootDir,
                                        StyleClassedTextArea consoleOutputArea,
                                        ConfigModel configModel) {
        BasicBuildService.Result result = basicBuildService.buildAtariProgram(
                sourceFile, projectRootDir, BasicBuildService.atariVariantFor(configModel));
        return handleAtariResult(result, "atari.info.basGenerated", "Programa Atari BASIC generado: {0}", consoleOutputArea);
    }

    /**
     * Tokeniza la fuente Atari BASIC y escribe la imagen ATR en la carpeta de
     * salida. Devuelve el ATR generado, o {@code null} si hubo un error que ya
     * se habra reportado por consola/UI.
     */
    private File buildAtariBasicAtr(File sourceFile,
                                    File projectRootDir,
                                    StyleClassedTextArea consoleOutputArea,
                                    ConfigModel configModel) {
        BasicBuildService.Result result = basicBuildService.buildAtariAtr(
                sourceFile, projectRootDir, BasicBuildService.atariVariantFor(configModel));
        return handleAtariResult(result, "atari.info.atrGenerated", "Imagen ATR generada: {0}", consoleOutputArea);
    }

    /**
     * Tokeniza la fuente Atari BASIC y escribe un XEX autoarrancable en la
     * carpeta de salida. El XEX necesita Atari BASIC Rev. B/C activo.
     */
    private File buildAtariBasicXex(File sourceFile,
                                    File projectRootDir,
                                    StyleClassedTextArea consoleOutputArea,
                                    ConfigModel configModel) {
        BasicBuildService.Result result = basicBuildService.buildAtariXex(
                sourceFile, projectRootDir, BasicBuildService.atariVariantFor(configModel));
        File xexFile = handleAtariResult(result, "atari.info.xexGenerated", "XEX generado: {0}", consoleOutputArea);
        if (xexFile != null) {
            terminalController.appendConsoleOutput(
                    msg("atari.info.xexRequiresBasic",
                            "El XEX requiere Atari BASIC Rev. B/C activo para ejecutarse."),
                    consoleOutputArea);
        }
        return xexFile;
    }

    /**
     * Escribe en consola el resultado de una exportación Atari BASIC y devuelve el fichero
     * generado, o {@code null} si hubo un error (ya reportado por consola/UI).
     */
    private File handleAtariResult(BasicBuildService.Result result,
                                   String generatedKey,
                                   String generatedFallback,
                                   StyleClassedTextArea consoleOutputArea) {
        if (result instanceof BasicBuildService.Result.Built built) {
            terminalController.appendConsoleOutput(
                    msgFmt(generatedKey, generatedFallback, built.output().getName()),
                    consoleOutputArea);
            return built.output();
        }
        if (result instanceof BasicBuildService.Result.OutputDirFailed failed) {
            terminalController.appendConsoleOutput(
                    msgFmt("atari.error.outputDir", "No se pudo crear la carpeta de salida: {0}", failed.outputDirectory()),
                    consoleOutputArea);
        } else if (result instanceof BasicBuildService.Result.SyntaxError syntax) {
            reportAtariSyntaxError(syntax.message(), consoleOutputArea);
        } else if (result instanceof BasicBuildService.Result.XexError xex) {
            reportAtariXexError(xex.message(), consoleOutputArea);
        } else if (result instanceof BasicBuildService.Result.WriteError write) {
            reportAtariWriteError(write.message(), consoleOutputArea);
        }
        return null;
    }

    private void reportAtariSyntaxError(String message, StyleClassedTextArea consoleOutputArea) {
        terminalController.appendConsoleOutput(
                msg("atari.error.syntax.prefix", "Error de sintaxis Atari BASIC") + ": " + message,
                consoleOutputArea);
        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle(msg("atari.error.syntax.title", "Error de sintaxis Atari BASIC"));
        alert.setHeaderText(msg("atari.error.syntax.header", "No se pudo generar el programa Atari BASIC"));
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void reportAtariWriteError(String message, StyleClassedTextArea consoleOutputArea) {
        terminalController.appendConsoleOutput(
                msgFmt("atari.error.write", "Error al generar la salida Atari BASIC: {0}", message),
                consoleOutputArea);
    }

    private void reportAtariXexError(String message, StyleClassedTextArea consoleOutputArea) {
        terminalController.appendConsoleOutput(
                msgFmt("atari.error.xex", "Error al empaquetar el XEX: {0}", message),
                consoleOutputArea);
        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle(msg("atari.error.xex.title", "Error al empaquetar el XEX"));
        alert.setHeaderText(msg("atari.error.xex.header", "No se pudo empaquetar el XEX"));
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Flujo "Ejecutar" de un proyecto Sinclair BASIC (ZX Spectrum): tokeniza la
     * fuente, escribe la cinta {@code .tap} en la carpeta de salida y abre JSpeccy
     * con ella. La cabecera del {@code .tap} fija la linea de arranque, de modo que
     * el programa se ejecuta al cargar la cinta.
     */
    private void runZxBasic(File sourceFile,
                            File projectRootDir,
                            StyleClassedTextArea consoleOutputArea,
                            Stage ownerStage) {
        File tapFile = buildZxTap(sourceFile, projectRootDir, consoleOutputArea);
        if (tapFile == null) {
            return;
        }
        RunTargetService.Resolution resolution = runTargets.resolveArtifact(
            RunTargetService.Platform.SPECTRUM, sourceFile, projectRootDir, Z88DK_PROFILE_SPECTRUM);
        if (resolution instanceof RunTargetService.Found found) {
            launchTarget(found.target(), false, consoleOutputArea, ownerStage, null);
        } else if (resolution instanceof RunTargetService.Missing missing) {
            reportMissingArtifact(missing, consoleOutputArea);
        }
    }

    /**
     * Flujo "Compilar" de un proyecto Sinclair BASIC: valida la sintaxis y deja la
     * cinta {@code .tap} en la carpeta de salida, sin lanzar el emulador.
     */
    private void compileZxBasic(File sourceFile,
                                File projectRootDir,
                                StyleClassedTextArea consoleOutputArea) {
        buildZxTap(sourceFile, projectRootDir, consoleOutputArea);
    }

    /**
     * Tokeniza la fuente Sinclair BASIC y escribe la cinta {@code .tap} en la
     * carpeta de salida. Devuelve el fichero generado, o {@code null} si hubo un
     * error que ya se habra reportado por consola/UI.
     */
    private File buildZxTap(File sourceFile,
                            File projectRootDir,
                            StyleClassedTextArea consoleOutputArea) {
        BasicBuildService.Result result = basicBuildService.buildZxTap(sourceFile, projectRootDir);
        if (result instanceof BasicBuildService.Result.Built built) {
            terminalController.appendConsoleOutput(
                    msgFmt("zx.info.tapGenerated", "Cinta Spectrum (.tap) generada: {0}", built.output().getName()),
                    consoleOutputArea);
            return built.output();
        }
        if (result instanceof BasicBuildService.Result.OutputDirFailed failed) {
            terminalController.appendConsoleOutput(
                    msgFmt("zx.error.outputDir", "No se pudo crear la carpeta de salida: {0}", failed.outputDirectory()),
                    consoleOutputArea);
        } else if (result instanceof BasicBuildService.Result.SyntaxError syntax) {
            reportZxSyntaxError(syntax.message(), consoleOutputArea);
        } else if (result instanceof BasicBuildService.Result.WriteError write) {
            reportZxWriteError(write.message(), consoleOutputArea);
        }
        return null;
    }

    private void reportZxSyntaxError(String message, StyleClassedTextArea consoleOutputArea) {
        terminalController.appendConsoleOutput(
                msg("zx.error.syntax.prefix", "Error de sintaxis Sinclair BASIC") + ": " + message,
                consoleOutputArea);
        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle(msg("zx.error.syntax.title", "Error de sintaxis Sinclair BASIC"));
        alert.setHeaderText(msg("zx.error.syntax.header", "No se pudo generar la cinta Spectrum"));
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void reportZxWriteError(String message, StyleClassedTextArea consoleOutputArea) {
        terminalController.appendConsoleOutput(
                msgFmt("zx.error.write", "Error al generar la salida Sinclair BASIC: {0}", message),
                consoleOutputArea);
    }

    /**
     * Ejecuta una ROM ya generada/existente, eligiendo emulador por extensión.
     */
    public void runRomFile(File romFile,
                           StyleClassedTextArea consoleOutputArea,
                           Stage ownerStage) {
        if (romFile == null || !romFile.isFile()) {
            terminalController.appendConsoleOutput(msg("build.rom.invalid", "No se puede ejecutar ROM: archivo no válido."), consoleOutputArea);
            return;
        }

        RunTargetService.Platform platform = runTargets.platformForRom(romFile).orElse(null);
        if (platform == null) {
            terminalController.appendConsoleOutput(
                msgFmt("build.rom.unsupported", "Extensión de ROM no soportada para ejecución directa: .{0}", RunTargetService.extensionOf(romFile)),
                consoleOutputArea
            );
            return;
        }
        launchTarget(new RunTargetService.RunTarget(platform, romFile), true, consoleOutputArea, ownerStage, null);
    }

    public boolean isSupportedRomFile(File file) {
        return runTargets.isSupportedRom(file);
    }

    /**
     * Lanza el emulador de la plataforma con el artefacto. {@code fromRomFile} solo cambia
     * el texto de consola de Emulicious/JSpeccy ("con ROM: ..."), como hasta ahora.
     */
    private void launchTarget(RunTargetService.RunTarget target,
                              boolean fromRomFile,
                              StyleClassedTextArea consoleOutputArea,
                              Stage ownerStage,
                              ConfigModel configModel) {
        File artifact = target.artifact();
        switch (target.platform()) {
            case GAMEBOY -> launchCoffeeGbRom(artifact, fromRomFile, consoleOutputArea, ownerStage);
            case SPECTRUM -> launchJSpeccyRom(artifact, fromRomFile, consoleOutputArea, ownerStage);
            case SMS -> launchSmsRom(artifact, consoleOutputArea, ownerStage);
            case MSX -> launchMsxRom(artifact, consoleOutputArea, ownerStage);
            case NES -> launchNesRom(artifact, consoleOutputArea, ownerStage);
            case CPC -> launchCap32Rom(artifact, consoleOutputArea, ownerStage);
            case ATARI -> launchAltirraRom(artifact, consoleOutputArea, ownerStage, configModel);
            case C64 -> launchViceRom(artifact, consoleOutputArea, ownerStage, configModel);
        }
    }

    private boolean shouldUseMakeBuild(String selectedCompiler, File selectedFile, File projectRootDir) {
        return makeBuildService.shouldUseMakeBuild(selectedCompiler, selectedFile, projectRootDir);
    }

    private boolean isMakeCompiler(String compiler) {
        return MakeBuildService.isMakeCompiler(compiler);
    }

    private void runMakeTarget(File selectedFile,
                               File projectRootDir,
                               ConfigModel configModel,
                               String selectedCompiler,
                               String target,
                               String monitorAction,
                               StyleClassedTextArea consoleOutputArea,
                               CompilationListener compilerOutputListener) {
        MakeBuildService.MakePlan plan = makeBuildService.plan(
            selectedFile, projectRootDir, configModel, selectedCompiler, target);

        if (plan instanceof MakeBuildService.MakePlan.Failed failed) {
            if (failed.problem() == BuildProblem.MAKEFILE_NOT_FOUND) {
                terminalController.appendConsoleOutput(
                    msgFmt("build.make.notFound", "No se encontró Makefile en: {0}", failed.detail().isEmpty() ? msg("build.make.noDirectory", "(sin directorio)") : failed.detail()),
                    consoleOutputArea
                );
                UserActionMonitor.errorOccurred(monitorAction, "Makefile no encontrado");
            } else {
                terminalController.appendConsoleOutput(
                    msg("build.make.toolNotFound", "No se encontró una herramienta make. Configura 'make_executable' (por ejemplo: mingw32-make)."),
                    consoleOutputArea
                );
                UserActionMonitor.errorOccurred(monitorAction, "make no encontrado");
            }
            return;
        }

        MakeBuildService.MakePlan.Ready ready = (MakeBuildService.MakePlan.Ready) plan;
        File makefile = ready.makefile();
        File workingDirectory = ready.workingDirectory();
        File outputDir = ready.outputDirectory();
        if (!ensureOutputDirectory(outputDir, consoleOutputArea)) {
            return;
        }

        if (ready.z88dkConfigMissing()) {
            terminalController.appendConsoleOutput(
                msg("build.make.zcccfg", "Aviso: no se pudo resolver ZCCCFG desde spectrum_bin. Revisa la ruta de Z88DK (bin o raíz)."),
                consoleOutputArea
            );
        }

        UserActionMonitor.compilationStarted("Makefile", makefile.getName());
        terminalController.appendConsoleOutput(msgFmt("build.make.running", "Ejecutando Makefile con: {0}", CompileCommandService.formatCommandForDisplay(ready.command())), consoleOutputArea);
        terminalController.appendConsoleOutput(msgFmt("build.make.workingDir", "Directorio de trabajo: {0}", workingDirectory.getAbsolutePath()), consoleOutputArea);
        terminalController.appendConsoleOutput("OUT_DIR: " + outputDir.getAbsolutePath(), consoleOutputArea);
        if (ready.environment().containsKey("ZCCCFG")) {
            terminalController.appendConsoleOutput("ZCCCFG: " + ready.environment().get("ZCCCFG"), consoleOutputArea);
        }

        startCompilationInBackground(
            makefile,
            ready.command().toArray(new String[0]),
            workingDirectory,
            // Forzamos modo Makefile para que se inyecten rutas de toolchains (z88dk/gbdk) en PATH.
            MakeBuildService.COMPILER_MAKEFILE,
            configModel,
            consoleOutputArea,
            compilerOutputListener,
            ready.environment(),
            exitCode -> {
                if (exitCode == 0) {
                    reportRelocation(makeBuildService.relocateArtifacts(workingDirectory, outputDir), consoleOutputArea);
                }
            }
        );
    }

    private void reportRelocation(MakeBuildService.Relocation relocation, StyleClassedTextArea consoleOutputArea) {
        for (String failure : relocation.failures()) {
            terminalController.appendConsoleOutput(msgFmt("build.make.moveFailed", "Aviso: no se pudo mover artefacto a out/: {0}", failure), consoleOutputArea);
        }
        if (relocation.moved() > 0) {
            terminalController.appendConsoleOutput(
                msgFmt("build.make.moved", "Artefactos de Makefile movidos a out/: {0}", String.valueOf(relocation.moved())),
                consoleOutputArea
            );
        }
    }

    private boolean isWindows() {
        return toolchains.isWindows();
    }

    /** "Lanzando X con ROM: ..." al abrir una ROM; "Lanzando X con: ..." tras compilar. */
    private String launchingMessage(String emulator, File romFile, boolean fromRomFile) {
        return fromRomFile
            ? msgFmt("build.emu.launchingRom", "Lanzando {0} con ROM: {1}", emulator, romFile.getName())
            : msgFmt("build.emu.launching", "Lanzando {0} con: {1}", emulator, romFile.getName());
    }

    private void launchCoffeeGbRom(File romFile, boolean fromRomFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage) {
        File emuliciousJar = toolchains.bundledEmulatorJar("Emulicious").orElse(null);

        if (emuliciousJar == null) {
            terminalController.appendConsoleOutput(
                msg("build.emu.emuliciousMissing", "No se encontró Emulicious.jar en la carpeta libs."),
                consoleOutputArea
            );
            return;
        }

        try {
            UserActionMonitor.emulatorLaunched("Emulicious", romFile.getName());
            EmulatorLauncher.LaunchResult launch = EmulatorLauncher.launchEmulicious(emuliciousJar, romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning("Emulicious");
            monitorEmulatorStartup("Emulicious", launch.process, ownerStage, consoleOutputArea);
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                launchingMessage("Emulicious", romFile, fromRomFile),
                consoleOutputArea
            );
        } catch (Exception e) {
            UserActionMonitor.executionError("Emulicious: " + e.getMessage());
            terminalController.appendConsoleOutput(msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "Emulicious", e.getMessage()), consoleOutputArea);
        }
    }

    private void launchJSpeccyRom(File romFile, boolean fromRomFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage) {
        try {
            UserActionMonitor.emulatorLaunched("JSpeccy", romFile.getName());
            EmulatorLauncher.launchJSpeccy(romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning("JSpeccy");
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                launchingMessage("JSpeccy", romFile, fromRomFile),
                consoleOutputArea
            );
        } catch (Exception ex) {
            UserActionMonitor.executionError("JSpeccy: " + ex.getMessage());
            Alert alert = new Alert(AlertType.ERROR);
            alert.setTitle(msg("build.emu.jspeccy.title", "Error al ejecutar emulador Spectrum"));
            alert.setHeaderText(msg("build.emu.jspeccy.header", "No se pudo iniciar JSpeccy integrado"));
            alert.setContentText(msg("build.emu.jspeccy.content", "Revisa que JSpeccy esté disponible en el classpath de la aplicación."));
            alert.showAndWait();
            terminalController.appendConsoleOutput(msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "JSpeccy", ex.getMessage()), consoleOutputArea);
        }
    }

    private void launchSmsRom(File romFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage) {
        File emuliciousJar = toolchains.bundledEmulatorJar("Emulicious").orElse(null);

        if (emuliciousJar == null) {
            terminalController.appendConsoleOutput(
                msg("build.emu.emuliciousMissing", "No se encontró Emulicious.jar en la carpeta libs."),
                consoleOutputArea
            );
            return;
        }

        try {
            UserActionMonitor.emulatorLaunched(EMULATOR_EMULICIOUS, romFile.getName());
            EmulatorLauncher.LaunchResult launch = EmulatorLauncher.launchSmsEmulator(emuliciousJar, romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning(EMULATOR_EMULICIOUS);
            monitorEmulatorStartup(EMULATOR_EMULICIOUS, launch.process, ownerStage, consoleOutputArea);
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launchingSms", "Lanzando Emulicious con ROM SMS/Game Gear: {0}", romFile.getName()),
                consoleOutputArea
            );
        } catch (Exception e) {
            UserActionMonitor.executionError(EMULATOR_EMULICIOUS + ": " + e.getMessage());
            terminalController.appendConsoleOutput(msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "Emulicious", e.getMessage()), consoleOutputArea);
        }
    }

    private void launchMsxRom(File romFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage) {
        try {
            File openMsxExe = EmulatorLauncher.resolveBundledOpenMsxExecutable();
            if (openMsxExe == null) {
                terminalController.appendConsoleOutput(
                    msg("build.emu.openMsxMissing", "No se encontró openMSX en libs/emulators/openmsx/openmsx.exe."),
                    consoleOutputArea
                );
                return;
            }

            UserActionMonitor.emulatorLaunched(EMULATOR_OPENMSX, romFile.getName());
            EmulatorLauncher.LaunchResult launch = EmulatorLauncher.launchOpenMsx(openMsxExe, romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning(EMULATOR_OPENMSX);
            monitorEmulatorStartup(EMULATOR_OPENMSX, launch.process, ownerStage, consoleOutputArea);
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launching", "Lanzando {0} con: {1}", "openMSX", romFile.getName()),
                consoleOutputArea
            );
        } catch (Exception ex) {
            UserActionMonitor.executionError(EMULATOR_OPENMSX + ": " + ex.getMessage());
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "openMSX", ex.getMessage()),
                consoleOutputArea
            );
        }
    }

    private void launchNesRom(File romFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage) {
        try {
            File mesenExe = EmulatorLauncher.resolveBundledMesenExecutable();
            if (mesenExe == null) {
                terminalController.appendConsoleOutput(
                    msg("build.emu.mesenMissing", "No se encontró Mesen en libs/emulators/mesen/Mesen.exe."),
                    consoleOutputArea
                );
                return;
            }

            UserActionMonitor.emulatorLaunched(EMULATOR_MESEN, romFile.getName());
            EmulatorLauncher.LaunchResult launch = EmulatorLauncher.launchMesen(mesenExe, romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning(EMULATOR_MESEN);
            monitorEmulatorStartup(EMULATOR_MESEN, launch.process, ownerStage, consoleOutputArea);
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launching", "Lanzando {0} con: {1}", "Mesen", romFile.getName()),
                consoleOutputArea
            );
        } catch (Exception ex) {
            UserActionMonitor.executionError(EMULATOR_MESEN + ": " + ex.getMessage());
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "Mesen", ex.getMessage()),
                consoleOutputArea
            );
        }
    }

    private void launchCap32Rom(File romFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage) {
        try {
            File cap32Exe = resolveCap32Executable();
            if (cap32Exe == null) {
                terminalController.appendConsoleOutput(
                    msg("build.emu.cap32Missing", "No se encontró Caprice32 en libs/emulators/cap32/cap32.exe."),
                    consoleOutputArea
                );
                return;
            }

            String mediaName = romFile != null ? romFile.getName() : "";
            String extension = RunTargetService.extensionOf(romFile);
            File loadableMedium = romFile;

            if ("edsk".equals(extension)) {
                terminalController.appendConsoleOutput(
                    msg("build.cap32.edsk", "Aviso: Caprice32 no admite .edsk. Se ha abierto el emulador; convierte el disco a .dsk para cargarlo automáticamente."),
                    consoleOutputArea
                );
            }

            if (!runTargets.isCap32Medium(romFile)) {
                terminalController.appendConsoleOutput(
                    msgFmt("build.cap32.unsupportedMedium", "Aviso: Caprice32 no admite .{0} como medio (admitidos: .dsk, .cdt, .voc, .cpr, .sna, .zip). Se abrirá el emulador sin cargar el archivo.", extension),
                    consoleOutputArea
                );
                loadableMedium = null;
            }

            UserActionMonitor.emulatorLaunched(EMULATOR_CAP32, mediaName);
            List<String> cap32Args = new ArrayList<>();
            String autoCommand = cpcDiskImageService.resolveCap32AutoCommand(loadableMedium).orElse(null);
            if (autoCommand != null) {
                cap32Args.add("--autocmd=" + autoCommand);
                terminalController.appendConsoleOutput(
                    msgFmt("build.cap32.autocmd", "Caprice32 arrancará con: {0}", autoCommand),
                    consoleOutputArea
                );
            }
            EmulatorLauncher.LaunchResult launch = EmulatorLauncher.launchCap32(cap32Exe, loadableMedium, consoleOutputArea, cap32Args);
            UserActionMonitor.emulatorRunning(EMULATOR_CAP32);
            monitorEmulatorStartup(EMULATOR_CAP32, launch.process, ownerStage, consoleOutputArea);
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launching", "Lanzando {0} con: {1}", "Caprice32", mediaName),
                consoleOutputArea
            );
        } catch (Exception ex) {
            UserActionMonitor.executionError(EMULATOR_CAP32 + ": " + ex.getMessage());
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "Caprice32", ex.getMessage()),
                consoleOutputArea
            );
        }
    }

    private boolean isSpectrumCompiler(String compiler) {
        return COMPILER_Z88DK.equalsIgnoreCase(compiler) || LEGACY_SPECTRUM.equalsIgnoreCase(compiler);
    }

    private boolean isGccCompiler(String compiler) {
        return CompileCommandService.isGccCompiler(compiler);
    }


    private File resolveCap32Executable() {
        return EmulatorLauncher.resolveBundledCap32Executable();
    }

    private String stripExtension(String fileName) {
        if (fileName == null) return "";
        int idx = fileName.lastIndexOf('.');
        return idx > 0 ? fileName.substring(0, idx) : fileName;
    }

    private File resolveOutputDirectory(File sourceFile, File projectRootDir) {
        return compileCommandService.outputDirectory(sourceFile, projectRootDir);
    }

    /**
     * Devuelve los artefactos compilados (ROMs/ejecutables) encontrados en la
     * carpeta out/ del proyecto, ordenados por fecha de modificación (más reciente
     * primero). Se usa para publicar releases en GitHub.
     */
    public List<File> resolveBuildArtifacts(File projectRootDir) {
        return runTargets.buildArtifacts(projectRootDir);
    }

    private void launchWithEmulator(String selectedEmulator,
                                    File sourceFile,
                                    File projectRootDir,
                                    StyleClassedTextArea consoleOutputArea,
                                    Stage ownerStage,
                                    ConfigModel configModel) {
        UserActionMonitor.executionStarted(selectedEmulator, sourceFile != null ? sourceFile.getName() : "(sin archivo)");

        String compiler = configModel != null ? configModel.getConfigProperty("compilador_seleccionado", "") : "";
        String z88dkProfile = configModel != null ? configModel.getConfigProperty("z88dk_profile", Z88DK_PROFILE_SPECTRUM) : Z88DK_PROFILE_SPECTRUM;
        String cc65Target = configModel != null ? configModel.getConfigProperty("cc65_target", CC65_TARGET_ATARI) : CC65_TARGET_ATARI;

        RunTargetService.Resolution resolution = runTargets.resolveForSource(
            selectedEmulator, compiler, z88dkProfile, cc65Target, sourceFile, projectRootDir);

        if (resolution instanceof RunTargetService.Found found) {
            launchTarget(found.target(), false, consoleOutputArea, ownerStage, configModel);
        } else if (resolution instanceof RunTargetService.Missing missing) {
            reportMissingArtifact(missing, consoleOutputArea);
        } else {
            terminalController.appendConsoleOutput(
                msgFmt("build.run.unsupportedEmulator", "Emulador no soportado o no configurado: {0}", selectedEmulator),
                consoleOutputArea
            );
        }
    }

    private void reportMissingArtifact(RunTargetService.Missing missing, StyleClassedTextArea consoleOutputArea) {
        switch (missing.platform()) {
            case GAMEBOY -> {
                terminalController.appendConsoleOutput(
                    msgFmt("build.missing.gb", "No se encontró la ROM de Game Boy para ejecutar: {0}", missing.expected().getAbsolutePath()),
                    consoleOutputArea
                );
                terminalController.appendConsoleOutput(
                    msg("build.missing.gb.hint", "Compila el proyecto con GBDK antes de lanzar Emulicious."),
                    consoleOutputArea
                );
            }
            case SPECTRUM -> {
                terminalController.appendConsoleOutput(
                    msg("build.missing.spectrum", "No se encontró un archivo compatible para JSpeccy (.tap, .sna o .z80)."),
                    consoleOutputArea
                );
                terminalController.appendConsoleOutput(
                    msg("build.missing.spectrum.hint", "Compila el proyecto para Spectrum antes de ejecutar con JSpeccy."),
                    consoleOutputArea
                );
            }
            case SMS -> terminalController.appendConsoleOutput(
                msg("build.missing.sms", "No se encontró un archivo SMS/Game Gear (.sms o .gg). Compila el proyecto antes de ejecutar."),
                consoleOutputArea
            );
            case MSX -> terminalController.appendConsoleOutput(
                msg("build.missing.msx", "No se encontró un archivo MSX (.rom/.bin/.dsk). Compila el proyecto antes de ejecutar."),
                consoleOutputArea
            );
            case NES -> terminalController.appendConsoleOutput(
                msg("build.missing.nes", "No se encontró un archivo NES (.nes). Compila el proyecto antes de ejecutar."),
                consoleOutputArea
            );
            case CPC -> {
                terminalController.appendConsoleOutput(
                    msg("build.missing.cpc", "No se encontró un archivo compatible para Caprice32 (.dsk, .cdt, .voc, .cpr, .sna o .zip)."),
                    consoleOutputArea
                );
                if (missing.expected() != null && missing.expected().exists()) {
                    terminalController.appendConsoleOutput(
                        msg("build.missing.cpc.container", "Se generó un .cpc, pero Caprice32 necesita .dsk/.cdt/.cpr. Activa -create-app y usa -subtype=dsk o -subtype=cpr."),
                        consoleOutputArea
                    );
                }
                terminalController.appendConsoleOutput(
                    msg("build.missing.cpc.hint", "Compila el proyecto para CPC antes de ejecutar en el emulador."),
                    consoleOutputArea
                );
            }
            case ATARI -> terminalController.appendConsoleOutput(
                msg("build.missing.atari", "No se encontró el archivo ejecutable para Atari (.xex/.atr/.com). Compila el proyecto antes de ejecutar."),
                consoleOutputArea
            );
            case C64 -> terminalController.appendConsoleOutput(
                msg("build.missing.c64", "No se encontró el archivo ejecutable para C64 (.prg/.d64). Compila el proyecto antes de ejecutar."),
                consoleOutputArea
            );
        }
    }

    private void launchAltirraRom(File romFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage, ConfigModel configModel) {
        try {
            String altirraPath = configModel != null ? configModel.getConfigProperty("altirra_bin", "") : "";
            File altirraExe = altirraPath.isBlank() ? new File("altirra64.exe") : new File(altirraPath);
            if (!altirraExe.exists()) {
                altirraExe = new File("altirra.exe");
            }
            if (!altirraExe.exists() && !altirraPath.isBlank()) {
                altirraExe = new File(altirraPath, "altirra64.exe");
            }
            if (!altirraExe.exists() && !altirraPath.isBlank()) {
                altirraExe = new File(altirraPath, "altirra.exe");
            }
            if (!altirraExe.exists()) {
                File bundledDir = new File(System.getProperty("user.dir"), "libs/emulators/Altirra");
                File bundledExe = new File(bundledDir, isWindows() ? "Altirra64.exe" : "Altirra");
                if (!bundledExe.exists()) bundledExe = new File(bundledDir, "Altirra.exe");
                if (bundledExe.exists()) altirraExe = bundledExe;
            }

            if (!altirraExe.exists()) {
                Alert alert = new Alert(AlertType.ERROR);
                alert.setTitle(msgFmt("build.emu.notFound.title", "Error al ejecutar emulador {0}", "Altirra"));
                alert.setHeaderText(msgFmt("build.emu.notFound.header", "No se encontró el ejecutable de {0}", "Altirra"));
                alert.setContentText(msg("build.emu.altirra.configure", "Por favor, configura la ruta de Altirra en las opciones de configuración."));
                alert.showAndWait();
                terminalController.appendConsoleOutput(msgFmt("build.emu.notFound.console", "ERROR: No se encontró el ejecutable de {0} en: {1}", "Altirra", altirraPath), consoleOutputArea);
                return;
            }

            UserActionMonitor.emulatorLaunched("Altirra", romFile.getName());
            EmulatorLauncher.launchAltirra(altirraExe, romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning("Altirra");
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launchingFile", "Lanzando {0} con archivo: {1}", "Altirra", romFile.getName()),
                consoleOutputArea
            );
        } catch (Exception ex) {
            UserActionMonitor.executionError("Altirra: " + ex.getMessage());
            Alert alert = new Alert(AlertType.ERROR);
            alert.setTitle(msgFmt("build.emu.failed.title", "Error al ejecutar {0}", "Altirra"));
            alert.setHeaderText(msgFmt("build.emu.failed.header", "No se pudo iniciar {0}", "Altirra"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
            terminalController.appendConsoleOutput(msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "Altirra", ex.getMessage()), consoleOutputArea);
        }
    }

    private void launchViceRom(File romFile, StyleClassedTextArea consoleOutputArea, Stage ownerStage, ConfigModel configModel) {
        try {
            String vicePath = configModel != null ? configModel.getConfigProperty("vice_bin", "") : "";
            File viceExe = vicePath.isBlank() ? null : new File(vicePath);
            if (viceExe == null || (viceExe.isDirectory() ? !new File(viceExe, isWindows() ? "x64sc.exe" : "x64sc").exists() : !viceExe.exists())) {
                viceExe = new File(vicePath, isWindows() ? "x64sc.exe" : "x64sc");
            }
            if (viceExe == null || !viceExe.exists()) {
                File bundledDir = new File(System.getProperty("user.dir"), "libs/emulators");
                File viceRoot = findViceRoot(bundledDir);
                if (viceRoot != null) {
                    File bundledExe = new File(viceRoot, isWindows() ? "x64sc.exe" : "x64sc");
                    if (!bundledExe.exists()) bundledExe = new File(viceRoot, "x64.exe");
                    if (bundledExe.exists()) viceExe = bundledExe;
                }
            }

            if (viceExe == null || !viceExe.exists()) {
                Alert alert = new Alert(AlertType.ERROR);
                alert.setTitle(msgFmt("build.emu.notFound.title", "Error al ejecutar emulador {0}", "VICE"));
                alert.setHeaderText(msgFmt("build.emu.notFound.header", "No se encontró el ejecutable de {0}", "VICE"));
                alert.setContentText(msg("build.emu.vice.configure", "Por favor, configura la ruta de VICE (x64sc.exe) en las opciones de configuración."));
                alert.showAndWait();
                terminalController.appendConsoleOutput(msgFmt("build.emu.notFound.console", "ERROR: No se encontró el ejecutable de {0} en: {1}", "VICE", vicePath), consoleOutputArea);
                return;
            }

            UserActionMonitor.emulatorLaunched("VICE", romFile.getName());
            EmulatorLauncher.launchVice(viceExe, romFile, consoleOutputArea, null);
            UserActionMonitor.emulatorRunning("VICE");
            handoffFocusToEmulator(ownerStage, consoleOutputArea);
            terminalController.appendConsoleOutput(
                msgFmt("build.emu.launchingFile", "Lanzando {0} con archivo: {1}", "VICE", romFile.getName()),
                consoleOutputArea
            );
        } catch (Exception ex) {
            UserActionMonitor.executionError("VICE: " + ex.getMessage());
            Alert alert = new Alert(AlertType.ERROR);
            alert.setTitle(msgFmt("build.emu.failed.title", "Error al ejecutar {0}", "VICE"));
            alert.setHeaderText(msgFmt("build.emu.failed.header", "No se pudo iniciar {0}", "VICE"));
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
            terminalController.appendConsoleOutput(msgFmt("build.emu.launchError", "Error al lanzar {0}: {1}", "VICE", ex.getMessage()), consoleOutputArea);
        }
    }

    private File findViceRoot(File parentDir) {
        File[] children = parentDir.listFiles();
        if (children == null) return null;
        for (File child : children) {
            if (!child.isDirectory()) continue;
            String name = child.getName().toLowerCase();
            if (name.contains("vice")) {
                File candidate = new File(child, isWindows() ? "x64sc.exe" : "x64sc");
                if (candidate.exists()) return child;
                File sub = findViceRoot(child);
                if (sub != null) return sub;
            }
        }
        return null;
    }

    /**
     * Ejecuta el binario nativo generado por el compilador GCC (C no retro).
     */
    private void runNativeExecutable(File sourceFile,
                                     File projectRootDir,
                                     StyleClassedTextArea consoleOutputArea,
                                     String terminalShell) {
        if (sourceFile == null) {
            terminalController.appendConsoleOutput(msg("build.run.noFile", "No hay archivo abierto para ejecutar."), consoleOutputArea);
            return;
        }

        String baseName = stripExtension(sourceFile.getName());
        File outputDir = resolveOutputDirectory(sourceFile, projectRootDir);
        File executable = new File(outputDir, isWindows() ? baseName + ".exe" : baseName);

        if (!executable.exists() || !executable.isFile()) {
            terminalController.appendConsoleOutput(
                msgFmt("build.native.missing", "No se encontró el ejecutable generado: {0}", executable.getAbsolutePath()),
                consoleOutputArea
            );
            terminalController.appendConsoleOutput(
                msg("build.native.missing.hint", "Compila el archivo con GCC antes de ejecutar."),
                consoleOutputArea
            );
            return;
        }

        terminalController.appendConsoleOutput(msgFmt("build.native.running", "Ejecutando: {0}", executable.getAbsolutePath()), consoleOutputArea);
        UserActionMonitor.executionStarted("Native", executable.getName());

        if (embeddedTerminalController != null
                && embeddedTerminalController.executeCommandInTerminal(buildTerminalCommand(executable, outputDir, terminalShell))) {
            terminalController.appendConsoleOutput(
                msg("build.native.inTerminal", "Programa lanzado en la terminal embebida. Para salir usa Ctrl+C."),
                consoleOutputArea
            );
            return;
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(executable.getAbsolutePath());
            pb.directory(outputDir);
            pb.redirectErrorStream(true);
            Process proc = pb.start();

            Thread runThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        terminalController.appendConsoleOutput(line, consoleOutputArea);
                    }
                } catch (Exception ignored) {
                }

                try {
                    int exitCode = proc.waitFor();
                    terminalController.appendConsoleOutput(
                        msgFmt("build.native.finished", "Programa finalizado. Código de salida: {0}", String.valueOf(exitCode)),
                        consoleOutputArea
                    );
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }, "native-exec-" + executable.getName());
            runThread.setDaemon(true);
            runThread.start();
        } catch (Exception e) {
            UserActionMonitor.executionError("Native: " + e.getMessage());
            terminalController.appendConsoleOutput(msgFmt("build.native.failed", "Error al ejecutar el programa: {0}", e.getMessage()), consoleOutputArea);
        }
    }

    /**
     * Construye el comando que se escribe en el shell de la terminal embebida para
     * ejecutar el binario nativo en el directorio de salida.
     */
    private String buildTerminalCommand(File executable, File outputDir, String shell) {
        if ("powershell".equalsIgnoreCase(shell) || "pwsh".equalsIgnoreCase(shell)) {
            String dir = outputDir.getAbsolutePath().replace("'", "''");
            String exe = executable.getAbsolutePath().replace("'", "''");
            return "Set-Location -LiteralPath '" + dir + "'; & '" + exe + "'";
        }
        if (isWindows()) {
            return "cd /d \"" + outputDir.getAbsolutePath() + "\" && \"" + executable.getAbsolutePath() + "\"";
        }
        return "cd \"" + outputDir.getAbsolutePath() + "\" && \"./" + executable.getName() + "\"";
    }

    private boolean ensureOutputDirectory(File outputDir, StyleClassedTextArea consoleOutputArea) {
        if (outputDir.exists() && outputDir.isDirectory()) return true;
        if (outputDir.mkdirs()) return true;

        terminalController.appendConsoleOutput(
            msgFmt("build.outputDir.failed", "No se pudo crear la carpeta de salida: {0}", outputDir.getAbsolutePath()),
            consoleOutputArea
        );
        return false;
    }

    // Detecta fallos de arranque del emulador sin bloquear la interfaz.
    private void monitorEmulatorStartup(String emulatorName, Process process, Stage ownerStage, StyleClassedTextArea consoleOutputArea) {
        if (process == null) return;

        Thread watcher = new Thread(() -> {
            try {
                boolean finishedQuickly = process.waitFor(1200, TimeUnit.MILLISECONDS);

                if (finishedQuickly) {
                    int exitCode = process.exitValue();
                    Platform.runLater(() -> {
                        terminalController.appendConsoleOutput(
                            msgFmt("build.emu.exitedEarly", "{0} se cerró durante el arranque. Código de salida: {1}", emulatorName, String.valueOf(exitCode)),
                            consoleOutputArea
                        );
                        if (ownerStage != null) {
                            try {
                                ownerStage.toFront();
                                ownerStage.requestFocus();
                            } catch (Exception ignored) {
                            }
                        }
                    });
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }, "emulator-startup-watch-" + emulatorName.replace(' ', '-').toLowerCase());

        watcher.setDaemon(true);
        watcher.start();
    }

    private void handoffFocusToEmulator(Stage ownerStage, StyleClassedTextArea consoleOutputArea) {
        if (ownerStage == null) return;

        Platform.runLater(() -> {
            try {
                // Evita enviar la app al fondo: en algunos entornos deja la UI aparentemente bloqueada.
                ownerStage.requestFocus();
            } catch (Exception ignored) {
            }
        });

        terminalController.appendConsoleOutput(
            msg("build.emu.focusHint", "Emulador lanzado. Si no responde al teclado, haz clic dentro de su ventana."),
            consoleOutputArea
        );
    }

    /**
     * Devuelve el archivo asociado al tab seleccionado actualmente.
     * @param tabPane
     * @param tabFileMap
     * @return Archivo asociado o null si no hay tab seleccionado o no tiene archivo.
     */
    private File getCurrentFile(TabPane tabPane, Map<Tab, File> tabFileMap) {
        Tab tab = fxUtils.getSelectedTab(tabPane);

        if (tab == null) return null;

        return tabFileMap.get(tab);
    }
}
