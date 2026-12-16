package com.retroeditor.service.build;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Ejecuta en un hilo de fondo los comandos de una compilación, uno tras otro, y se para
 * en el primero que termina con código distinto de 0. Entrega la salida (stdout y stderr
 * mezclados) línea a línea y permite cancelar la compilación en curso.
 *
 * <p>No depende de JavaFX: los avisos al {@link Listener} llegan desde el hilo de fondo y
 * es quien escucha el que debe pasar al hilo de la interfaz si lo necesita.</p>
 */
public final class CompilationRunner {

    /** Lo que hay que ejecutar. */
    public record Job(List<List<String>> commands,
                      File workingDirectory,
                      List<String> pathPrepend,
                      Map<String, String> extraEnvironment) {
        public Job {
            commands = commands.stream().map(List::copyOf).toList();
            // Las rutas configuradas pueden venir vacías o nulas: se ignoran al preparar el PATH.
            pathPrepend = pathPrepend != null
                ? pathPrepend.stream().filter(Objects::nonNull).toList()
                : List.of();
            extraEnvironment = extraEnvironment != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(extraEnvironment))
                : Map.of();
        }
    }

    /** Avisos de la compilación. Todos llegan desde el hilo de fondo, en este orden. */
    public interface Listener {
        /** Una línea de salida del compilador. */
        default void onLine(String line) { }

        /** Todos los comandos han terminado (o uno ha fallado): código del último ejecutado. */
        default void onFinished(int exitCode) { }

        /** El hilo se interrumpió mientras esperaba al compilador. */
        default void onInterrupted() { }

        /** No se pudo lanzar o leer el compilador. */
        default void onFailed(Exception error) { }

        /** Siempre se llama al final, cuando la compilación ya no cuenta como activa. */
        default void onCompleted() { }
    }

    private final AtomicReference<Process> activeProcess = new AtomicReference<>();
    private final AtomicReference<Thread> activeThread = new AtomicReference<>();
    private final Charset outputCharset;

    public CompilationRunner() {
        // Los compiladores escriben con la codificación de la consola del sistema; en Java 17
        // es la misma que usaba el InputStreamReader sin charset, ahora declarada en un solo sitio.
        this(Charset.defaultCharset());
    }

    public CompilationRunner(Charset outputCharset) {
        this.outputCharset = Objects.requireNonNull(outputCharset, "outputCharset");
    }

    /** Indica si hay una compilación lanzada por este runner que aún no ha terminado. */
    public boolean isRunning() {
        Thread thread = activeThread.get();
        return thread != null && thread.isAlive();
    }

    /**
     * Lanza la compilación en un hilo daemon con el nombre indicado y devuelve ese hilo.
     * No comprueba si ya hay otra en curso: eso lo decide quien llama.
     */
    public Thread start(Job job, String threadName, Listener listener) {
        Objects.requireNonNull(job, "job");
        Listener safeListener = listener != null ? listener : new Listener() { };

        Thread thread = new Thread(() -> run(job, safeListener), threadName);
        thread.setDaemon(true);
        activeThread.set(thread);
        thread.start();
        return thread;
    }

    /**
     * Cancela la compilación en curso: termina el proceso (a la fuerza si no acaba en 2 s)
     * e interrumpe el hilo. No hace nada si no hay ninguna.
     */
    public void cancel() {
        Process process = activeProcess.getAndSet(null);
        Thread thread = activeThread.getAndSet(null);

        if (process != null) {
            try {
                process.destroy();
                if (!process.waitFor(2, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ignored) {
                // El proceso ya no existe o no se puede terminar: nada más que hacer.
            }
        }

        if (thread != null && thread.isAlive()) {
            thread.interrupt();
        }
    }

    private void run(Job job, Listener listener) {
        try {
            int exitCode = 0;
            for (List<String> command : job.commands()) {
                exitCode = runCommand(command, job, listener);
                if (exitCode != 0) {
                    break;
                }
            }
            listener.onFinished(exitCode);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            listener.onInterrupted();
        } catch (Exception e) {
            listener.onFailed(e);
        } finally {
            activeProcess.set(null);
            activeThread.compareAndSet(Thread.currentThread(), null);
            listener.onCompleted();
        }
    }

    private int runCommand(List<String> command, Job job, Listener listener) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        if (job.workingDirectory() != null) {
            pb.directory(job.workingDirectory());
        }
        pb.redirectErrorStream(true);

        for (String dir : job.pathPrepend()) {
            ToolchainLocator.prependToPath(pb.environment(), dir);
        }
        pb.environment().putAll(job.extraEnvironment());

        Process proc = pb.start();
        activeProcess.set(proc);
        // Ningun compilador necesita entrada. Si se deja abierta, una herramienta que la lea
        // (p. ej. el enlazador de GBDK cuando recibe una opcion que no entiende pasa a modo
        // interactivo) se queda esperando para siempre.
        try {
            proc.getOutputStream().close();
        } catch (IOException ignored) {
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream(), outputCharset))) {
            String line;
            while ((line = reader.readLine()) != null) {
                listener.onLine(line);
            }
        }

        int exitCode = proc.waitFor();
        closeQuietly(proc);
        activeProcess.compareAndSet(proc, null);
        return exitCode;
    }

    private static void closeQuietly(Process proc) {
        try {
            proc.getInputStream().close();
        } catch (Exception ignored) {
        }
        try {
            proc.getErrorStream().close();
        } catch (Exception ignored) {
        }
        try {
            proc.getOutputStream().close();
        } catch (Exception ignored) {
        }
    }
}
