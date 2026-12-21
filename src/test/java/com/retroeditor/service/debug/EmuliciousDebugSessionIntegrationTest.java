package com.retroeditor.service.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.retroeditor.service.build.CompileCommandService;
import com.retroeditor.service.build.RealBuild;

/**
 * Depura de verdad con el Emulicious incluido una ROM compilada por el driver GBDK con
 * {@code -debug}. Abre la ventana del emulador unos segundos.
 */
class EmuliciousDebugSessionIntegrationTest {

    @TempDir
    Path project;

    private File source;
    private File rom;
    private File emulicious;

    /** Líneas de game.c: TICK_LINE es "counter++;" dentro de tick(); MAIN_LINE, "counter = 0;". */
    static final int TICK_LINE = 7;
    static final int MAIN_LINE = 11;

    @BeforeEach
    void build() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Emulicious necesita escritorio");
        // En los runners de GitHub Actions Emulicious conecta, pero no responde a "launch"
        // (no llega a abrir la ventana del emulador): el test solo corre en un escritorio real.
        assumeFalse("true".equalsIgnoreCase(System.getenv("CI")),
            "Emulicious no arranca la ROM en GitHub Actions");
        Path root = RealBuild.toolchainsRoot();
        emulicious = root.resolve("libs/emulators/emulicious/Emulicious.jar").toFile();
        assertTrue(emulicious.isFile(), "falta " + emulicious);

        source = project.resolve("game.c").toFile();
        Files.writeString(source.toPath(), String.join("\n",
            "#include <gb/gb.h>",
            "#include <stdint.h>",
            "",
            "uint8_t counter;",
            "",
            "void tick(void) {",
            "    counter++;",
            "}",
            "",
            "void main(void) {",
            "    counter = 0;",
            "    while (1) {",
            "        tick();",
            "        wait_vbl_done();",
            "    }",
            "}", ""));
        RealBuild.Result result = RealBuild.run(root, source, project.toFile(),
            RealBuild.config(Map.of("gbdk_extra_args", "-debug")), CompileCommandService.COMPILER_GBDK);
        assertEquals(0, result.exitCode(), result::describe);
        rom = project.resolve("out/game.gb").toFile();
        assertTrue(project.resolve("out/game.cdb").toFile().isFile(), "el driver no generó el .cdb\n" + result.describe());
    }

    /** Recoge los avisos de la sesión. */
    static final class Events implements EmuliciousDebugSession.Listener {
        final BlockingQueue<String> stops = new LinkedBlockingQueue<>();
        final CountDownLatch terminated = new CountDownLatch(1);

        @Override public void stopped(String reason) { stops.add(reason); }
        @Override public void continued() { }
        @Override public void output(String text) { }
        @Override public void terminated() { terminated.countDown(); }

        String nextStop() throws InterruptedException {
            String reason = stops.poll(20, TimeUnit.SECONDS);
            assertNotNull(reason, "el programa no se paró");
            return reason;
        }
    }

    @Test
    void stopsAtABreakpointShowsTheCStackEvaluatesAndSteps() throws Exception {
        Events events = new Events();
        try (EmuliciousDebugSession session = EmuliciousDebugSession.start(emulicious, rom, List.of(project.toFile()),
                Map.of(source, List.of(TICK_LINE)), events)) {
            assertEquals("breakpoint", events.nextStop());

            List<EmuliciousDebugSession.Frame> frames = session.stackTrace().get(10, TimeUnit.SECONDS);
            assertEquals("tick()", frames.get(0).name());
            assertEquals(TICK_LINE, frames.get(0).line());
            assertTrue(EmuliciousDebugSession.sameFile(source, frames.get(0).file().orElseThrow()));
            assertEquals("main()", frames.get(1).name());

            assertFalse(session.scopes(frames.get(0).id()).get(10, TimeUnit.SECONDS).isEmpty());
            String before = session.evaluate("counter", frames.get(0).id()).get(10, TimeUnit.SECONDS).value();

            session.resume().get(10, TimeUnit.SECONDS);
            assertEquals("breakpoint", events.nextStop());
            String after = session.evaluate("counter", frames.get(0).id()).get(10, TimeUnit.SECONDS).value();
            assertEquals(Integer.parseInt(before) + 1, Integer.parseInt(after), "counter++ entre dos paradas");

            session.stepOver().get(10, TimeUnit.SECONDS);
            assertEquals("step", events.nextStop());
        }
        assertTrue(events.terminated.await(10, TimeUnit.SECONDS));
    }

    @Test
    void breakpointOnTheFirstLineOfMainStopsThere() throws Exception {
        Events events = new Events();
        try (EmuliciousDebugSession session = EmuliciousDebugSession.start(emulicious, rom, List.of(project.toFile()),
                Map.of(source, List.of(MAIN_LINE)), events)) {
            assertEquals("breakpoint", events.nextStop());
            assertEquals(MAIN_LINE, session.stackTrace().get(10, TimeUnit.SECONDS).get(0).line());
        }
    }
}
