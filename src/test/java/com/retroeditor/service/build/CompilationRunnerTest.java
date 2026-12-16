package com.retroeditor.service.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CompilationRunnerTest {

    /**
     * Compilador falso que se lanza como proceso aparte. Argumentos:
     * {@code print:<texto>}, {@code utf8:<texto>} (bytes UTF-8 en crudo), {@code env:<VAR>},
     * {@code cwd}, {@code sleep:<ms>}, {@code exit:<código>}, {@code stdin} (lee la entrada hasta
     * el final, como el enlazador de GBDK en modo interactivo).
     */
    public static final class FakeCompiler {
        public static void main(String[] args) throws Exception {
            for (String arg : args) {
                String[] parts = arg.split(":", 2);
                String value = parts.length > 1 ? parts[1] : "";
                switch (parts[0]) {
                    case "print" -> System.out.println(value);
                    case "err" -> System.err.println(value);
                    case "utf8" -> {
                        System.out.write((value + "\n").getBytes(StandardCharsets.UTF_8));
                        System.out.flush();
                    }
                    case "env" -> System.out.println(value + "=" + System.getenv(value));
                    case "cwd" -> System.out.println("cwd=" + new File("").getAbsolutePath());
                    case "stdin" -> System.out.println("stdin=" + System.in.readAllBytes().length);
                    case "sleep" -> {
                        System.out.flush();
                        Thread.sleep(Long.parseLong(value));
                    }
                    case "exit" -> {
                        System.out.flush();
                        System.exit(Integer.parseInt(value));
                    }
                    default -> throw new IllegalArgumentException(arg);
                }
            }
        }
    }

    /** Registra los avisos del runner en orden. */
    private static class Recorder implements CompilationRunner.Listener {
        final List<String> events = Collections.synchronizedList(new ArrayList<>());
        final List<String> lines = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch completed = new CountDownLatch(1);
        volatile Exception failure;

        @Override public void onLine(String line) { lines.add(line); events.add("line"); }
        @Override public void onFinished(int exitCode) { events.add("finished:" + exitCode); }
        @Override public void onInterrupted() { events.add("interrupted"); }
        @Override public void onFailed(Exception error) { failure = error; events.add("failed"); }
        @Override public void onCompleted() { events.add("completed"); completed.countDown(); }

        void await() throws InterruptedException {
            assertTrue(completed.await(30, TimeUnit.SECONDS), "la compilación no terminó: " + events);
        }

        String lastEvents(int n) {
            List<String> copy = new ArrayList<>(events);
            return String.join(",", copy.subList(Math.max(0, copy.size() - n), copy.size()));
        }
    }

    @TempDir
    Path tempDir;

    private static List<String> fake(String... args) {
        String java = ProcessHandle.current().info().command()
            .orElse(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        List<String> cmd = new ArrayList<>(List.of(
            java, "-cp", System.getProperty("java.class.path"), FakeCompiler.class.getName()));
        cmd.addAll(List.of(args));
        return cmd;
    }

    private static CompilationRunner.Job job(List<List<String>> commands) {
        return new CompilationRunner.Job(commands, null, List.of(), Map.of());
    }

    @Test
    void runsCommandsInOrderAndReportsOutputThenFinish() throws Exception {
        CompilationRunner runner = new CompilationRunner();
        Recorder recorder = new Recorder();

        runner.start(job(List.of(fake("print:uno", "err:dos"), fake("print:tres"))), "compiler-test", recorder);
        recorder.await();

        assertEquals(List.of("uno", "dos", "tres"), recorder.lines);
        assertEquals("finished:0,completed", recorder.lastEvents(2));
        assertFalse(runner.isRunning());
    }

    @Test
    void compilersThatReadStandardInputSeeItClosedInsteadOfHanging() throws Exception {
        CompilationRunner runner = new CompilationRunner();
        Recorder recorder = new Recorder();

        runner.start(job(List.of(fake("stdin", "print:fin"))), "compiler-test", recorder);
        recorder.await();

        assertEquals(List.of("stdin=0", "fin"), recorder.lines);
        assertEquals("finished:0,completed", recorder.lastEvents(2));
    }

    @Test
    void stopsAtFirstFailingCommandAndReportsItsExitCode() throws Exception {
        CompilationRunner runner = new CompilationRunner();
        Recorder recorder = new Recorder();

        runner.start(job(List.of(fake("print:compilando", "exit:3"), fake("print:enlazando"))), "compiler-test", recorder);
        recorder.await();

        assertEquals(List.of("compilando"), recorder.lines);
        assertEquals("finished:3,completed", recorder.lastEvents(2));
    }

    @Test
    void appliesWorkingDirectoryPathAndExtraEnvironment() throws Exception {
        File workDir = Files.createDirectories(tempDir.resolve("work")).toFile();
        File toolDir = Files.createDirectories(tempDir.resolve("tools/bin")).toFile();
        CompilationRunner runner = new CompilationRunner();
        Recorder recorder = new Recorder();

        runner.start(new CompilationRunner.Job(
            List.of(fake("cwd", "env:ZCCCFG", "env:PATH")),
            workDir,
            java.util.Arrays.asList(null, "", toolDir.getAbsolutePath()),
            Map.of("ZCCCFG", "C:/z88dk/lib/config")
        ), "compiler-test", recorder);
        recorder.await();

        assertEquals("cwd=" + workDir.getAbsolutePath(), recorder.lines.get(0));
        assertEquals("ZCCCFG=C:/z88dk/lib/config", recorder.lines.get(1));
        assertTrue(recorder.lines.get(2).startsWith("PATH=" + toolDir.getAbsolutePath() + File.pathSeparator),
            recorder.lines.get(2));
    }

    @Test
    void readsOutputWithTheConfiguredCharset() throws Exception {
        CompilationRunner runner = new CompilationRunner(StandardCharsets.UTF_8);
        Recorder recorder = new Recorder();

        runner.start(job(List.of(fake("utf8:Compilación terminada: ñandú"))), "compiler-test", recorder);
        recorder.await();

        assertEquals(List.of("Compilación terminada: ñandú"), recorder.lines);
    }

    @Test
    void reportsFailureWhenTheCompilerCannotStart() throws Exception {
        CompilationRunner runner = new CompilationRunner();
        Recorder recorder = new Recorder();

        runner.start(job(List.of(List.of(tempDir.resolve("no-existe.exe").toString()))), "compiler-test", recorder);
        recorder.await();

        assertNotNull(recorder.failure);
        assertTrue(recorder.failure instanceof IOException, String.valueOf(recorder.failure));
        assertEquals("failed,completed", recorder.lastEvents(2));
        assertFalse(runner.isRunning());
    }

    @Test
    void listenerExceptionInOnFinishedIsReportedAsFailure() throws Exception {
        CompilationRunner runner = new CompilationRunner();
        Recorder recorder = new Recorder() {
            @Override public void onFinished(int exitCode) {
                super.onFinished(exitCode);
                throw new IllegalStateException("fallo al recolocar artefactos");
            }
        };

        runner.start(job(List.of(fake("print:ok"))), "compiler-test", recorder);
        recorder.await();

        assertEquals("finished:0,failed,completed", recorder.lastEvents(3));
    }

    @Test
    void cancelStopsALongRunningCompilation() throws Exception {
        CompilationRunner runner = new CompilationRunner();
        CountDownLatch started = new CountDownLatch(1);
        Recorder recorder = new Recorder() {
            @Override public void onLine(String line) {
                super.onLine(line);
                started.countDown();
            }
        };

        Thread thread = runner.start(job(List.of(fake("print:listo", "sleep:60000"), fake("print:nunca"))), "compiler-test", recorder);
        assertTrue(started.await(30, TimeUnit.SECONDS));
        assertTrue(runner.isRunning());

        long before = System.nanoTime();
        runner.cancel();
        recorder.await();

        assertTrue(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - before) < 15, "la cancelación tardó demasiado");
        assertFalse(recorder.lines.contains("nunca"));
        assertTrue(recorder.events.contains("completed"));
        thread.join(5000);
        assertFalse(runner.isRunning());
    }

    @Test
    void cancelWithoutCompilationDoesNothing() {
        CompilationRunner runner = new CompilationRunner();
        runner.cancel();
        assertFalse(runner.isRunning());
    }
}
