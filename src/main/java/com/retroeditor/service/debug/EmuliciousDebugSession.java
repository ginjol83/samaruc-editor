package com.retroeditor.service.debug;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.retroeditor.service.JavaExecutableLocator;

/**
 * Sesión de depuración con Emulicious por su servidor DAP ({@code -remotedebug <puerto>}).
 *
 * <p>Particularidades de Emulicious comprobadas con la versión incluida:
 * <ul>
 *   <li>No admite {@code configurationDone}: si se envía, el hilo del adaptador muere.</li>
 *   <li>Rechaza {@code setBreakpoints} antes de {@code launch} ("Adapter not ready"), y
 *       {@code launch} arranca la ROM enseguida. Por eso se lanza con {@code stopOnEntry}
 *       (para en la primera línea de {@code main}), se ponen los breakpoints y se continúa.</li>
 *   <li>{@code disconnect} no cierra el emulador: lo cierra {@link #close()}.</li>
 *   <li>Lee la información de depuración del {@code .cdb} junto a la ROM ({@code lcc -debug}).</li>
 * </ul>
 *
 * Los métodos devuelven futuros completados en el hilo lector del DAP; el listener también se
 * llama desde ese hilo.
 */
public final class EmuliciousDebugSession implements Closeable {

    /** Avisos de la sesión. */
    public interface Listener {
        /** El programa se ha parado ({@code reason}: breakpoint, step, pause, entry...). */
        void stopped(String reason);

        /** El programa sigue ejecutándose. */
        void continued();

        /** Texto del adaptador o del emulador. */
        void output(String text);

        /** La sesión ha terminado (emulador cerrado o conexión perdida). */
        void terminated();
    }

    /** Un nivel de la pila de llamadas. */
    public record Frame(int id, String name, Optional<File> file, int line) {
    }

    /** Grupo de variables de un nivel de la pila (locales, registros...). */
    public record Scope(String name, int reference) {
    }

    /**
     * Una variable; {@code reference} &gt; 0 si tiene hijos (se piden con {@link #variables}).
     */
    public record Variable(String name, String value, String type, int reference) {
    }

    private static final long CONNECT_TIMEOUT_MILLIS = 30_000;

    private final Process process;
    private final DapClient client;
    private final Listener listener;
    private volatile int threadId = 1;
    /** Mientras arranca se ocultan la parada de entrada y su continuación. */
    private volatile boolean starting = true;
    private volatile boolean terminated;

    private EmuliciousDebugSession(Process process, DapClient client, Listener listener) {
        this.process = process;
        this.client = client;
        this.listener = listener;
    }

    /**
     * Arranca Emulicious, carga {@code rom}, pone los breakpoints y deja el programa corriendo
     * (o parado si hay un breakpoint en la primera línea de {@code main}). Bloquea hasta que la
     * sesión está lista: llamarlo fuera del hilo de JavaFX.
     *
     * @param sourceFolders carpetas con los fuentes: Emulicious solo busca los del {@code .cdb}
     *                      junto a la ROM y en estas (sin ellas no encuentra los {@code .c} de {@code src/})
     * @param breakpoints   líneas (desde 1) por fichero fuente
     */
    public static EmuliciousDebugSession start(File emuliciousJar, File rom, Collection<File> sourceFolders,
                                               Map<File, ? extends Collection<Integer>> breakpoints,
                                               Listener listener) throws IOException {
        int port = freePort();
        ProcessBuilder builder = new ProcessBuilder(JavaExecutableLocator.locate(), "-jar",
            emuliciousJar.getAbsolutePath(), "-remotedebug", String.valueOf(port));
        builder.redirectErrorStream(true);
        Process process = builder.start();
        pump(process, listener);

        EventRouter router = new EventRouter();
        DapClient client = connect(port, process, router);
        EmuliciousDebugSession session = new EmuliciousDebugSession(process, client, listener);
        router.attach(session);
        try {
            session.initialize(rom, sourceFolders, breakpoints);
            return session;
        } catch (IOException | RuntimeException e) {
            session.close();
            throw e;
        }
    }

    private static DapClient connect(int port, Process process, EventRouter router) throws IOException {
        long deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MILLIS;
        IOException last = null;
        while (System.currentTimeMillis() < deadline) {
            if (!process.isAlive()) throw new IOException("Emulicious se cerró al arrancar (código " + process.exitValue() + ")");
            try {
                return DapClient.connect("127.0.0.1", port, 1000, router::dispatch, router::closed);
            } catch (IOException e) {
                last = e;
                try {
                    Thread.sleep(300);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrumpido", interrupted);
                }
            }
        }
        process.destroyForcibly();
        throw new IOException("Emulicious no abrió el puerto de depuración " + port, last);
    }

    /** Lleva los eventos del cliente a la sesión, que se crea después de conectar. */
    private static final class EventRouter {
        private EmuliciousDebugSession session;
        private final List<JsonNode> early = new ArrayList<>();

        synchronized void dispatch(JsonNode event) {
            if (session == null) {
                early.add(event);
            } else {
                session.onEvent(event);
            }
        }

        synchronized void attach(EmuliciousDebugSession attached) {
            session = attached;
            early.forEach(attached::onEvent);
            early.clear();
        }

        synchronized void closed() {
            if (session != null) session.onClosed();
        }
    }

    private void initialize(File rom, Collection<File> sourceFolders,
                            Map<File, ? extends Collection<Integer>> breakpoints) throws IOException {
        ObjectNode init = client.arguments();
        init.put("clientID", "samaruc");
        init.put("clientName", "Samaruc");
        init.put("adapterID", "emulicious-debugger");
        init.put("linesStartAt1", true);
        init.put("columnsStartAt1", true);
        init.put("pathFormat", "path");
        await(client.request("initialize", init));

        ObjectNode launch = client.arguments();
        launch.put("program", rom.getAbsolutePath());
        launch.put("stopOnEntry", true);
        launch.put("additionalSrcFolders", String.join(File.pathSeparator,
            sourceFolders.stream().map(File::getAbsolutePath).distinct().toList()));
        CompletableFuture<Void> entry = stoppedOnce();
        await(client.request("launch", launch));
        await(entry);

        for (Map.Entry<File, ? extends Collection<Integer>> file : breakpoints.entrySet()) {
            await(setBreakpoints(file.getKey(), file.getValue()));
        }

        // Parado en la primera línea de main: si ahí hay un breakpoint, se queda parado.
        List<Frame> frames = await(stackTrace());
        boolean breakpointAtEntry = !frames.isEmpty() && frames.get(0).file().isPresent()
            && breakpoints.entrySet().stream().anyMatch(e ->
                sameFile(e.getKey(), frames.get(0).file().get()) && e.getValue().contains(frames.get(0).line()));
        starting = false;
        if (breakpointAtEntry) {
            listener.stopped("breakpoint");
        } else {
            await(resume());
        }
    }

    private CompletableFuture<Void> entryStop;

    private synchronized CompletableFuture<Void> stoppedOnce() {
        entryStop = new CompletableFuture<>();
        return entryStop;
    }

    private void onEvent(JsonNode event) {
        JsonNode body = event.path("body");
        switch (event.path("event").asText()) {
            case "stopped" -> {
                if (body.has("threadId")) threadId = body.path("threadId").asInt(1);
                CompletableFuture<Void> waiting;
                synchronized (this) {
                    waiting = entryStop;
                    entryStop = null;
                }
                if (waiting != null) {
                    waiting.complete(null);
                } else if (!starting) {
                    listener.stopped(body.path("reason").asText("pause"));
                }
            }
            case "continued" -> {
                if (!starting) listener.continued();
            }
            case "output" -> listener.output(body.path("output").asText(""));
            case "terminated", "exited" -> onClosed();
            default -> {
                // capabilities, initialized, breakpoint...: no hacen falta
            }
        }
    }

    private void onClosed() {
        if (terminated) return;
        terminated = true;
        listener.terminated();
    }

    // ---- Peticiones ----

    /** Pone los breakpoints de {@code source} (sustituye los anteriores); devuelve las líneas aceptadas. */
    public CompletableFuture<List<Integer>> setBreakpoints(File source, Collection<Integer> lines) {
        ObjectNode args = client.arguments();
        args.putObject("source").put("path", source.getAbsolutePath());
        ArrayNode list = args.putArray("breakpoints");
        ArrayNode plain = args.putArray("lines");
        for (int line : lines) {
            list.addObject().put("line", line);
            plain.add(line);
        }
        return client.request("setBreakpoints", args).thenApply(body -> {
            List<Integer> verified = new ArrayList<>();
            for (JsonNode bp : body.path("breakpoints")) {
                if (bp.path("verified").asBoolean(false) && bp.has("line")) verified.add(bp.path("line").asInt());
            }
            return verified;
        });
    }

    public CompletableFuture<Void> resume() {
        return threadRequest("continue");
    }

    public CompletableFuture<Void> stepOver() {
        return threadRequest("next");
    }

    public CompletableFuture<Void> stepIn() {
        return threadRequest("stepIn");
    }

    public CompletableFuture<Void> stepOut() {
        return threadRequest("stepOut");
    }

    public CompletableFuture<Void> pause() {
        return threadRequest("pause");
    }

    public CompletableFuture<List<Frame>> stackTrace() {
        ObjectNode args = client.arguments();
        args.put("threadId", threadId);
        return client.request("stackTrace", args).thenApply(body -> {
            List<Frame> frames = new ArrayList<>();
            for (JsonNode frame : body.path("stackFrames")) {
                String path = frame.path("source").path("path").asText("");
                frames.add(new Frame(frame.path("id").asInt(), frame.path("name").asText(""),
                    path.isEmpty() ? Optional.empty() : Optional.of(new File(path)), frame.path("line").asInt(0)));
            }
            return frames;
        });
    }

    public CompletableFuture<List<Scope>> scopes(int frameId) {
        ObjectNode args = client.arguments();
        args.put("frameId", frameId);
        return client.request("scopes", args).thenApply(body -> {
            List<Scope> scopes = new ArrayList<>();
            for (JsonNode scope : body.path("scopes")) {
                scopes.add(new Scope(scope.path("name").asText(""), scope.path("variablesReference").asInt()));
            }
            return scopes;
        });
    }

    public CompletableFuture<List<Variable>> variables(int reference) {
        ObjectNode args = client.arguments();
        args.put("variablesReference", reference);
        return client.request("variables", args).thenApply(body -> {
            List<Variable> variables = new ArrayList<>();
            for (JsonNode variable : body.path("variables")) {
                variables.add(new Variable(variable.path("name").asText(""), variable.path("value").asText(""),
                    variable.path("type").asText(""), variable.path("variablesReference").asInt()));
            }
            return variables;
        });
    }

    /** Valor de una expresión C (una variable, por ejemplo) en el nivel {@code frameId} de la pila. */
    public CompletableFuture<Variable> evaluate(String expression, int frameId) {
        ObjectNode args = client.arguments();
        args.put("expression", expression);
        args.put("frameId", frameId);
        args.put("context", "watch");
        return client.request("evaluate", args).thenApply(body -> new Variable(expression,
            body.path("result").asText(""), body.path("type").asText(""),
            // Emulicious manda variablesReference como texto
            body.path("variablesReference").asInt()));
    }

    public boolean isTerminated() {
        return terminated || !process.isAlive();
    }

    /** Termina la sesión y cierra el emulador. */
    @Override
    public void close() {
        if (!client.isClosed()) {
            ObjectNode args = client.arguments();
            args.put("terminateDebuggee", true);
            try {
                client.request("disconnect", args).get(2, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // se cierra igualmente
            }
            client.close();
        }
        process.destroy();
        try {
            if (!process.waitFor(3, TimeUnit.SECONDS)) process.destroyForcibly();
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
        onClosed();
    }

    // ---- Utilidades ----

    private CompletableFuture<Void> threadRequest(String command) {
        ObjectNode args = client.arguments();
        args.put("threadId", threadId);
        return client.request(command, args).thenApply(body -> null);
    }

    private static <T> T await(CompletableFuture<T> future) throws IOException {
        try {
            return future.get(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrumpido", e);
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new IOException("Depurador: " + cause.getMessage(), cause);
        }
    }

    static boolean sameFile(File a, File b) {
        try {
            return a.getCanonicalFile().equals(b.getCanonicalFile());
        } catch (IOException e) {
            return a.getAbsoluteFile().equals(b.getAbsoluteFile());
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void pump(Process process, Listener listener) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    listener.output(line + System.lineSeparator());
                }
            } catch (IOException ignored) {
                // emulador cerrado
            }
        }, "emulicious-output");
        thread.setDaemon(true);
        thread.start();
    }
}
