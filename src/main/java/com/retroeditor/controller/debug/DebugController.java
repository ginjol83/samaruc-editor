package com.retroeditor.controller.debug;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

import com.retroeditor.service.AppLogger;
import com.retroeditor.service.debug.BreakpointService;
import com.retroeditor.service.debug.EmuliciousDebugSession;
import com.retroeditor.service.debug.EmuliciousDebugSession.Frame;
import com.retroeditor.util.EditorLineHighlight;
import com.retroeditor.util.LineNumberGutter;

import javafx.application.Platform;
import javafx.scene.control.Tab;

/**
 * Depurador de Game Boy con Emulicious: breakpoints en el margen de los editores, sesión DAP y
 * pestaña "Depurar". Se usa desde el hilo de JavaFX; las peticiones al emulador van en segundo
 * plano y sus respuestas vuelven con {@link Platform#runLater}.
 */
public final class DebugController {

    /** Lo que el depurador necesita de la ventana principal. */
    public interface Host {
        /** Fichero y línea (desde 1) del cursor en la pestaña activa. */
        Optional<FileLine> caret();

        /** Editor abierto de {@code file}, si lo hay. */
        Optional<CodeArea> codeAreaFor(File file);

        /** Abre {@code file} (si no lo está) y lleva el cursor a {@code line}. */
        void openAt(File file, int line);

        void console(String text);

        /**
         * Compila con información de depuración y entrega la ROM, o avisa de que no la hay
         * (compilación fallida o no lanzada); ambos en el hilo de JavaFX.
         */
        void buildForDebug(Consumer<File> onRom, Runnable onFailure);

        /** Emulicious.jar incluido. */
        Optional<File> emulicious();

        /** Carpetas donde Emulicious debe buscar los fuentes (proyecto). */
        List<File> sourceFolders();

        /** Muestra la pestaña "Depurar" del panel inferior. */
        void showDebugTab();
    }

    public record FileLine(File file, int line) {
    }

    private static final String STYLE_EXECUTION = "debug-execution-line";
    private static final String ATTACHED_KEY = "samaruc.debug.attached";

    private final BreakpointService breakpoints;
    private final BiFunction<String, String, String> messages;
    private final Host host;
    private final DebugPanel panel;
    private EmuliciousDebugSession session;
    private boolean starting;
    /** Dónde está parado el programa (fichero canónico) o null. */
    private FileLine execution;

    public DebugController(BreakpointService breakpoints, BiFunction<String, String, String> messages, Host host) {
        this.breakpoints = breakpoints;
        this.messages = messages;
        this.host = host;
        this.panel = new DebugPanel(messages, new DebugPanel.Actions() {
            @Override public void start() { DebugController.this.start(); }
            @Override public void resume() { DebugController.this.resume(); }
            @Override public void pause() { run(EmuliciousDebugSession::pause); }
            @Override public void stepOver() { DebugController.this.stepOver(); }
            @Override public void stepIn() { DebugController.this.stepIn(); }
            @Override public void stepOut() { DebugController.this.stepOut(); }
            @Override public void stop() { DebugController.this.stop(); }
            @Override public void frameSelected(Frame frame) { showFrame(frame, false); }
            @Override public void watchesChanged() { refreshWatches(currentFrameId()); }
        });
        breakpoints.addListener(this::breakpointsChanged);
    }

    public Tab tab() {
        return panel.tab();
    }

    public void refreshTexts() {
        panel.refreshTexts();
    }

    public boolean isActive() {
        return session != null || starting;
    }

    // ---- Editores ----

    /** Activa los breakpoints en el margen del editor de {@code file} (una vez por editor). */
    public void attach(CodeArea area, File file) {
        if (area == null || file == null || area.getProperties().containsKey(ATTACHED_KEY)) return;
        area.getProperties().put(ATTACHED_KEY, Boolean.TRUE);
        File key = BreakpointService.key(file);
        LineNumberGutter.setDebugMarkers(area, new LineNumberGutter.DebugMarkers(
            line -> breakpoints.has(key, line),
            () -> execution != null && execution.file().equals(key) ? execution.line() : 0,
            line -> breakpoints.toggle(key, line)));
        // Los breakpoints siguen a su línea al insertar o borrar líneas por encima.
        area.plainTextChanges().subscribe(change -> {
            int line = area.offsetToPosition(change.getPosition(), Bias.Forward).getMajor() + 1;
            int removed = countLines(change.getRemoved());
            int inserted = countLines(change.getInserted());
            if (removed > 0) breakpoints.shift(key, line + 1, -removed);
            if (inserted > 0) breakpoints.shift(key, line + 1, inserted);
        });
    }

    private static int countLines(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') count++;
        }
        return count;
    }

    /** F9: pone o quita el breakpoint de la línea del cursor. */
    public void toggleBreakpointAtCaret() {
        host.caret().ifPresent(caret -> breakpoints.toggle(caret.file(), caret.line()));
    }

    private void breakpointsChanged(File file) {
        host.codeAreaFor(file).ifPresent(LineNumberGutter::refresh);
        EmuliciousDebugSession current = session;
        if (current != null && !starting) {
            current.setBreakpoints(file, breakpoints.lines(file)).exceptionally(error -> {
                log("setBreakpoints", error);
                return List.of();
            });
        }
    }

    // ---- Sesión ----

    /** F7: compila con depuración y arranca Emulicious; si ya hay sesión, continúa. */
    public void start() {
        if (starting) return;
        if (session != null) {
            resume();
            return;
        }
        Optional<File> emulicious = host.emulicious();
        if (emulicious.isEmpty()) {
            host.console(msg("debug.noEmulicious", "No se encuentra Emulicious (libs/emulators/emulicious/Emulicious.jar)."));
            return;
        }
        host.showDebugTab();
        starting = true;
        panel.setState(DebugPanel.State.STARTING);
        host.buildForDebug(rom -> launch(emulicious.get(), rom), () -> {
            if (session == null && starting) {
                starting = false;
                panel.setState(DebugPanel.State.IDLE);
            }
        });
    }

    private void launch(File emulicious, File rom) {
        host.console(msg("debug.starting", "Depurando {0} en Emulicious...").replace("{0}", rom.getName()));
        var snapshot = breakpoints.all();
        List<File> folders = host.sourceFolders();
        Thread thread = new Thread(() -> {
            try {
                EmuliciousDebugSession started = EmuliciousDebugSession.start(emulicious, rom, folders, snapshot, listener());
                Platform.runLater(() -> {
                    session = started;
                    starting = false;
                    if (started.isTerminated()) {
                        ended();
                        return;
                    }
                    // Breakpoints cambiados mientras arrancaba
                    if (!breakpoints.all().equals(snapshot)) {
                        breakpoints.all().keySet().forEach(this::breakpointsChanged);
                        snapshot.keySet().stream().filter(f -> !breakpoints.all().containsKey(f))
                            .forEach(this::breakpointsChanged);
                    }
                    if (panelStateStopped) {
                        onStopped();     // breakpoint en la primera línea de main
                    } else {
                        panel.setState(DebugPanel.State.RUNNING);
                    }
                });
            } catch (Exception e) {
                AppLogger.error("DebugController", "No se pudo arrancar la depuración", e);
                Platform.runLater(() -> {
                    starting = false;
                    panel.setState(DebugPanel.State.IDLE);
                    host.console(msg("debug.failed", "No se pudo depurar: {0}").replace("{0}", String.valueOf(e.getMessage())));
                });
            }
        }, "debug-start");
        thread.setDaemon(true);
        thread.start();
    }

    /** Si la sesión avisó de una parada antes de terminar de arrancar. */
    private boolean panelStateStopped;

    private EmuliciousDebugSession.Listener listener() {
        return new EmuliciousDebugSession.Listener() {
            @Override
            public void stopped(String reason) {
                Platform.runLater(() -> onStopped());
            }

            @Override
            public void continued() {
                Platform.runLater(() -> onRunning());
            }

            @Override
            public void output(String text) {
                String line = text.strip();
                if (!line.isEmpty()) Platform.runLater(() -> host.console("[Emulicious] " + line));
            }

            @Override
            public void terminated() {
                Platform.runLater(() -> ended());
            }
        };
    }

    private void onStopped() {
        panelStateStopped = true;
        EmuliciousDebugSession current = session;
        panel.setState(DebugPanel.State.STOPPED);
        if (current == null) return;  // aún arrancando: lo repite launch() al guardar la sesión
        current.stackTrace().whenComplete((frames, error) -> Platform.runLater(() -> {
            if (error != null) {
                log("stackTrace", error);
                return;
            }
            panel.showStack(frames);
            if (!frames.isEmpty()) showFrame(frames.get(0), true);
        }));
    }

    private void onRunning() {
        panelStateStopped = false;
        setExecution(null);
        panel.setState(DebugPanel.State.RUNNING);
    }

    private Frame currentFrame;

    private int currentFrameId() {
        return currentFrame == null ? 0 : currentFrame.id();
    }

    private void showFrame(Frame frame, boolean top) {
        currentFrame = frame;
        frame.file().ifPresent(file -> {
            host.openAt(file, frame.line());
            setExecution(new FileLine(BreakpointService.key(file), frame.line()));
        });
        EmuliciousDebugSession current = session;
        if (current == null) return;
        current.scopes(frame.id()).whenComplete((scopes, error) -> Platform.runLater(() -> {
            if (error != null) {
                log("scopes", error);
                return;
            }
            List<DebugPanel.Node> nodes = new ArrayList<>();
            scopes.forEach(scope -> nodes.add(new DebugPanel.Node(scope.name(), "", scope.reference())));
            panel.showScopes(nodes, (reference, children) -> current.variables(reference)
                .whenComplete((variables, failure) -> Platform.runLater(() -> {
                    if (failure != null) {
                        log("variables", failure);
                        children.accept(List.of());
                    } else {
                        children.accept(variables.stream().map(DebugPanel::node).toList());
                    }
                })));
        }));
        refreshWatches(frame.id());
    }

    private void refreshWatches(int frameId) {
        EmuliciousDebugSession current = session;
        if (current == null || !panelStateStopped) return;
        for (String expression : panel.watchExpressions()) {
            current.evaluate(expression, frameId).whenComplete((value, error) -> Platform.runLater(() ->
                panel.showWatchValue(expression, error != null
                    ? msg("debug.watch.error", "<no disponible>")
                    : value.value())));
        }
    }

    /** Marca la línea en ejecución (null la quita) en el editor y en el margen. */
    private void setExecution(FileLine line) {
        FileLine previous = execution;
        execution = line;
        if (previous != null) {
            host.codeAreaFor(previous.file()).ifPresent(area -> {
                paint(area, previous.line(), false);
                LineNumberGutter.refresh(area);
            });
        }
        if (line != null) {
            host.codeAreaFor(line.file()).ifPresent(area -> {
                paint(area, line.line(), true);
                LineNumberGutter.refresh(area);
            });
        }
    }

    private static void paint(CodeArea area, int line, boolean on) {
        int paragraph = line - 1;
        if (paragraph < 0 || paragraph >= area.getParagraphs().size()) return;
        List<String> styles = new ArrayList<>(area.getParagraph(paragraph).getParagraphStyle());
        styles.remove(STYLE_EXECUTION);
        if (on) styles = EditorLineHighlight.withStyle(styles, STYLE_EXECUTION);
        area.setParagraphStyle(paragraph, styles);
    }

    public void resume() {
        run(EmuliciousDebugSession::resume);
    }

    public void stepOver() {
        run(EmuliciousDebugSession::stepOver);
    }

    public void stepIn() {
        run(EmuliciousDebugSession::stepIn);
    }

    public void stepOut() {
        run(EmuliciousDebugSession::stepOut);
    }

    /** Pide algo a la sesión; si era continuar o un paso, el programa vuelve a correr. */
    private void run(java.util.function.Function<EmuliciousDebugSession, CompletableFuture<Void>> action) {
        EmuliciousDebugSession current = session;
        if (current == null) return;
        boolean wasStopped = panelStateStopped;
        if (wasStopped) {
            // Emulicious no manda "continued": corre hasta la próxima parada, que llega después.
            onRunning();
        }
        action.apply(current).whenComplete((ok, error) -> {
            if (error != null) log("petición", error);
        });
    }

    /** Shift+F7: termina la sesión y cierra Emulicious. */
    public void stop() {
        EmuliciousDebugSession current = session;
        if (current == null) return;
        Thread thread = new Thread(current::close, "debug-stop");
        thread.setDaemon(true);
        thread.start();
    }

    private void ended() {
        if (session == null && !starting) return;
        session = null;
        starting = false;
        panelStateStopped = false;
        currentFrame = null;
        setExecution(null);
        panel.setState(DebugPanel.State.IDLE);
        host.console(msg("debug.ended", "Depuración terminada."));
    }

    /** Al cerrar la aplicación. */
    public void shutdown() {
        EmuliciousDebugSession current = session;
        session = null;
        if (current != null) current.close();
    }

    private void log(String what, Throwable error) {
        AppLogger.error("DebugController", what, error);
    }

    private String msg(String key, String fallback) {
        return messages.apply(key, fallback);
    }
}
